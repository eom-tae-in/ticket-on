import { useQuery } from "@tanstack/react-query";
import { api, call } from "@/shared/api/client";

/** 로그인한 관리자. 불러오는 중에는 data가 없다 */
export function useAdminAccount() {
  return useQuery({ queryKey: ["admin", "me"], queryFn: () => call(api.GET("/api/admin/me")), staleTime: Infinity });
}

/** 최고 관리자만 하는 일(영구 정지, 차단 해제, 관리자 계정)을 보일지 */
export function useIsSuperAdmin(): boolean {
  return useAdminAccount().data?.grade === "SUPER_ADMIN";
}
