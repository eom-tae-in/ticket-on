import type { EventPath } from "@/shared/event/organizerEventApi";
import { useAction } from "@/shared/lib/useAction";
import { CHECKIN_ENTRANCE_PAGE } from "@/shared/navigation/checkinPages";
import { chooseCheckinEvent } from "./checkinSetupApi";

/** 운영진 로그인 그대로 이 행사의 검표 화면을 연다. 앞서 본 행사가 남지 않게 새로 연다 */
export function useOpenCheckin(event: EventPath) {
  return useAction(async () => {
    await chooseCheckinEvent(event);
    window.location.assign(CHECKIN_ENTRANCE_PAGE);
  });
}
