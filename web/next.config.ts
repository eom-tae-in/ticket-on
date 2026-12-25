import type { NextConfig } from "next";

/** API 서버 주소. 브라우저는 이 주소를 모르고 화면과 같은 주소의 /api로만 부른다(docs/16 "서버와 연결"). 빌드할 때 정해진다 */
const apiServerUrl = process.env.API_SERVER_URL ?? "http://localhost:8080";

/** 포스터와 로고의 공개 주소. API 서버의 LOCAL_STORAGE_PUBLIC_BASE_URL과 같은 곳이다. 이 주소의 그림만 작게 줄여 보낸다. 빌드할 때 정해진다 */
const imageBaseUrl = process.env.IMAGE_BASE_URL ?? "http://localhost:8080/api/public/files";

/** 브라우저가 지킬 보안 규칙. API 응답에는 API 서버가 따로 붙인다 */
const securityHeaders = [
  // 다른 사이트가 우리 화면을 몰래 겹쳐 놓고 누르게 하지 못한다
  { key: "Content-Security-Policy", value: "frame-ancestors 'none'; base-uri 'self'; object-src 'none'" },
  { key: "X-Frame-Options", value: "DENY" },
  { key: "X-Content-Type-Options", value: "nosniff" },
  // 바깥 사이트로 나갈 때 티켓 · 초대권 링크의 비밀 값이 함께 넘어가지 않는다
  { key: "Referrer-Policy", value: "strict-origin-when-cross-origin" },
  // 카메라는 검표 화면이 QR을 읽을 때만 쓴다
  { key: "Permissions-Policy", value: "camera=(self), microphone=(), geolocation=()" },
  { key: "Strict-Transport-Security", value: "max-age=31536000" },
];

const nextConfig: NextConfig = {
  cacheComponents: true,
  partialPrefetching: true,
  poweredByHeader: false,
  // 배포 이미지(deploy/web.Dockerfile)는 실행에 필요한 파일만 담는다. 로컬과 e2e는 next start를 그대로 쓴다
  output: process.env.BUILD_STANDALONE ? "standalone" : undefined,
  images: {
    remotePatterns: [new URL(`${imageBaseUrl}/**`)],
    // 개발할 때는 그림이 내 컴퓨터에 있다. 운영에서는 내부 주소를 열지 못하게 막아 둔다
    dangerouslyAllowLocalIP: new URL(imageBaseUrl).hostname === "localhost",
  },
  // 서버에서 그리는 화면(shared/api/serverApi)도 같은 주소를 쓴다
  env: { API_SERVER_URL: apiServerUrl },
  headers() {
    return [{ source: "/((?!api/).*)", headers: securityHeaders }];
  },
  rewrites() {
    return [{ source: "/api/:path*", destination: `${apiServerUrl}/api/:path*` }];
  },
};

export default nextConfig;
