#!/usr/bin/env bash
# DB와 파일을 떠 둔다. 인자 없이 부르면 하루에 한 번 되풀이하고, once를 주면 한 번만 뜬다 (deploy/README.md)
set -euo pipefail
umask 077

take() {
  local stamp
  stamp=$(date -u +%Y%m%d-%H%M%S)
  # 다 뜬 뒤에 이름을 바꿔, 뜨다 만 파일이 백업으로 보이지 않게 한다
  pg_dump --format=custom --file="/backups/.db-$stamp.part"
  mv "/backups/.db-$stamp.part" "/backups/db-$stamp.dump"
  tar -C /data/files -czf "/backups/.files-$stamp.part" .
  mv "/backups/.files-$stamp.part" "/backups/files-$stamp.tar.gz"
  find /backups -maxdepth 1 -type f \( -name 'db-*.dump' -o -name 'files-*.tar.gz' -o -name '.*.part' \) -mtime +6 -delete
  echo "백업을 떴습니다: $stamp"
}

if [ "${1:-}" = once ]; then
  take
  exit
fi
while true; do
  # 다시 켤 때마다 뜨지 않도록 마지막 백업에서 하루를 센다
  if [ -z "$(find /backups -maxdepth 1 -name 'db-*.dump' -mmin -1440 | head -1)" ]; then
    # 새 프로세스로 부른다. 함수를 || 앞에 두면 중간에 실패해도 멈추지 않아 반쪽 백업이 남는다
    bash "$0" once || echo "백업을 뜨지 못했습니다. 잠시 뒤에 다시 뜹니다" >&2
  fi
  sleep 600
done
