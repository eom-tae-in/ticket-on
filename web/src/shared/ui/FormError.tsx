import type { ApiError } from "@/shared/api/ApiError";
import { Banner } from "@/shared/ui/Banner";

/** 칸에 붙지 않는 오류. 서버가 준 문구를 그대로 보인다 */
export function FormError({ error }: { error?: ApiError }) {
  return error ? <Banner tone="danger" title={error.message} /> : null;
}
