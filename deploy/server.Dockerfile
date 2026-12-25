# API 서버와 배치 이미지. 빌드된 jar만 담는다 (./gradlew :app-api:bootJar :app-batch:bootJar 뒤에 만든다)
#   docker build -f deploy/server.Dockerfile --build-arg MODULE=app-api -t ticket-on-api .
FROM eclipse-temurin:25-jre
ARG MODULE
# 파일 저장 위치는 볼륨이 붙는 자리다. 볼륨이 이 폴더의 주인을 이어받는다
RUN useradd --system --uid 10001 ticketon \
 && mkdir -p /data/files && chown ticketon /data/files
COPY ${MODULE}/build/libs/${MODULE}.jar /app/app.jar
USER ticketon
# 메모리는 compose가 정한 한도를 따라 잡고, 메모리가 바닥나면 멈춘 채 버티지 않고 죽어서 다시 뜬다
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=60 -XX:+ExitOnOutOfMemoryError -Dfile.encoding=UTF-8"
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
