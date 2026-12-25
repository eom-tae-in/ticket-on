# 화면 서버 이미지. API 주소와 그림 주소는 빌드할 때 정해진다 (web/next.config.ts)
#   docker build -f deploy/web.Dockerfile --build-arg IMAGE_BASE_URL=https://<주소>/api/public/files -t ticket-on-web .
FROM node:24-alpine AS build
WORKDIR /app
COPY web/package.json web/package-lock.json ./
RUN npm ci
COPY web/ ./
ARG API_SERVER_URL=http://api:8080
ARG IMAGE_BASE_URL
ENV API_SERVER_URL=${API_SERVER_URL} IMAGE_BASE_URL=${IMAGE_BASE_URL} BUILD_STANDALONE=1 NEXT_TELEMETRY_DISABLED=1
RUN test -n "$IMAGE_BASE_URL" && npm run build

FROM node:24-alpine
WORKDIR /app
ENV NODE_ENV=production HOSTNAME=0.0.0.0 PORT=3000 NEXT_TELEMETRY_DISABLED=1
COPY --from=build --chown=node:node /app/.next/standalone ./
COPY --from=build --chown=node:node /app/.next/static ./.next/static
USER node
CMD ["node", "server.js"]
