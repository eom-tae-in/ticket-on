import type { NextConfig } from "next";

/** API 서버 주소. 브라우저는 이 주소를 모르고 화면과 같은 주소의 /api로만 부른다(docs/16 "서버와 연결"). 빌드할 때 정해진다 */
const apiServerUrl = process.env.API_SERVER_URL ?? "http://localhost:8080";

const nextConfig: NextConfig = {
  cacheComponents: true,
  partialPrefetching: true,
  // 서버에서 그리는 화면(shared/api/serverApi)도 같은 주소를 쓴다
  env: { API_SERVER_URL: apiServerUrl },
  rewrites() {
    return [{ source: "/api/:path*", destination: `${apiServerUrl}/api/:path*` }];
  },
};

export default nextConfig;
