# 배포

리눅스 서버 한 대에 Docker Compose로 모두 올린다. 바깥에 열린 것은 맨 앞 프록시(80, 443)뿐이다.

```
인터넷 → proxy(Caddy, 인증서) → web(화면) → api(API 서버) → postgres
                                             batch(정해진 시각 작업) ↗
backup: 하루 한 번 DB와 파일을 ./backups에 떠 둔다
```

| 파일 | 하는 일 |
|---|---|
| `compose.yaml` | 서버에서 띄우는 것 전부 |
| `Caddyfile` | 맨 앞 프록시. 인증서를 스스로 받고 갱신한다 |
| `.env.example` | 서버의 `.env`에 채울 값 |
| `backup.sh` | 백업 |
| `server.Dockerfile`, `web.Dockerfile` | 이미지. GitHub Actions가 만든다 |
| `../.github/workflows/deploy.yml` | main의 CI가 통과하면 이미지를 만들어 서버에 올린다 |

메모리는 2GB를 기준으로 잡았다. 평소에 약 0.7GB, 60명이 동시에 쉬지 않고 부를 때 약 1.1GB를 쓴다(2026-12-25에 잼). 한도(`mem_limit`)의 합이 2GB에 가까우니 아래처럼 스왑 2GB를 함께 둔다. 서버에서 이미지를 만들지 않는다.

## 처음 한 번

1. 서버에 Docker를 설치하고, 방화벽에서 22, 80, 443만 연다. 스왑을 만든다.
   ```bash
   sudo fallocate -l 2G /swapfile && sudo chmod 600 /swapfile && sudo mkswap /swapfile && sudo swapon /swapfile
   echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab
   ```
2. 도메인의 A 레코드를 서버 주소로 둔다. **AAAA(IPv6) 레코드는 두지 않는다.** Docker를 거친 IPv6 접속은 모두 같은 주소로 보여, 한 사람의 로그인 시도 제한이 다른 사람까지 막는다.
3. 서버의 홈 폴더에 `ticket-on/`을 만들고 `.env.example`을 `.env`로 복사해 채운다. `chmod 600 .env`.
4. 배포용 SSH 키를 새로 만들어 공개 키를 서버의 `~/.ssh/authorized_keys`에 넣는다. 그 사용자는 `docker` 그룹에 있어야 한다.
5. GitHub 저장소 설정에 아래 값을 넣는다. `DEPLOY_HOST`를 넣기 전에는 배포 작업이 아무것도 하지 않으므로 마지막에 넣는다.

| 종류 | 이름 | 값 |
|---|---|---|
| Secret | `DEPLOY_SSH_KEY` | 배포용 비밀 키 |
| Variable | `DEPLOY_KNOWN_HOSTS` | `ssh-keyscan -t ed25519 <서버 주소>`의 결과. 서버에서 본 지문과 같은지 확인한다 |
| Variable | `DEPLOY_USER` | 서버 사용자 |
| Variable | `SITE_ADDRESS` | 서비스 주소. `.env`와 같은 값 |
| Variable | `DEPLOY_RUNNER` | 서버가 ARM일 때만 `ubuntu-24.04-arm` |
| Variable | `DEPLOY_HOST` | 서버 주소 |

6. Actions에서 "배포"를 직접 실행한다. 그 뒤로는 main에 합쳐질 때마다 스스로 올라간다.
7. 관리자 화면(`/admin`)에 로그인되면 `.env`에서 `FIRST_SUPER_ADMIN_*` 두 값을 지운다.
8. 업체에 주소를 등록한다.
   - 토스 웹훅: `https://<주소>/api/webhooks/toss`
   - 카카오 콜백: `https://<주소>/api/auth/audience/oauth2/callback/kakao`
   - 구글 콜백: `https://<주소>/api/auth/audience/oauth2/callback/google`

서비스 주소를 바꾸면 화면 이미지를 다시 만들어야 한다. 그림 주소가 이미지를 만들 때 정해진다.

## 자주 쓰는 명령

서버의 `ticket-on/`에서 부른다.

```bash
docker compose ps                    # 상태
docker compose logs -f --tail 100 api
docker compose up -d                 # .env를 고친 뒤 적용
```

**앞 버전으로 되돌리기**는 그 커밋의 이미지를 지정한다. DB 구조는 되돌아가지 않으므로, 그 사이에 마이그레이션이 있었으면 되돌리지 말고 고쳐서 다시 올린다.

```bash
IMAGE_TAG=<커밋 전체 번호> docker compose up -d
```

## 백업과 되살리기

`backups/`에 7일 치가 남는다. 같은 디스크라 서버가 통째로 사라지면 함께 사라진다. 서버 업체의 자동 스냅샷을 함께 켠다.

```bash
docker compose exec backup bash /backup.sh once      # 지금 한 번 뜨기

# 되살리기. 지금 데이터는 백업 때의 것으로 바뀐다
docker compose stop web api batch
docker compose exec backup pg_restore --clean --if-exists --single-transaction --dbname=ticketon /backups/db-<시각>.dump
docker compose run --rm --no-deps -v ticket-on_files:/restore --entrypoint tar backup -C /restore -xzpf /backups/files-<시각>.tar.gz
docker compose up -d
```

## 내 컴퓨터에서 띄워 보기

`SITE_ADDRESS=ticketon.localhost`로 `.env`를 채우면 Caddy가 자체 인증서로 띄운다. 이미지는 저장소 루트에서 만들고 `IMAGE_PREFIX=ticket-on`을 넣는다.

```bash
./gradlew :app-api:bootJar :app-batch:bootJar
docker build -f deploy/server.Dockerfile --build-arg MODULE=app-api -t ticket-on-api .
docker build -f deploy/server.Dockerfile --build-arg MODULE=app-batch -t ticket-on-batch .
docker build -f deploy/web.Dockerfile --build-arg IMAGE_BASE_URL=https://ticketon.localhost/api/public/files -t ticket-on-web .
docker compose -f deploy/compose.yaml up -d
```

포스터는 이 주소에서 보이지 않는다. 화면 서버가 내부 주소의 그림을 열지 않게 막아 두었다.
