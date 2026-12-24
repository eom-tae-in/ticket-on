import { formatLongDate, formatLongMonthDay, formatTime } from "@/shared/lib/koreanTime";
import { Banner } from "@/shared/ui/Banner";
import type { PublicEvent } from "@/shared/event/loadEvent";
import { OpeningCountdown } from "./OpeningCountdown";

/** 지금 바로 예매할 수 없는 까닭. 예매할 수 있으면 아무것도 보이지 않는다 */
export function EventNotice({ event }: { event: PublicEvent }) {
  if (event.preview) {
    return (
      <Banner tone="info" title="미리보기 화면입니다">
        이 링크로는 예매할 수 없습니다.
      </Banner>
    );
  }
  switch (event.status) {
    case "AWAITING_OPEN":
      return event.bookingOpensAt ? (
        <Banner
          tone="info"
          title={`${formatLongMonthDay(event.bookingOpensAt)} ${formatTime(event.bookingOpensAt)}에 예매가 열립니다`}
        >
          <OpeningCountdown serverTime={event.serverTime} opensAt={event.bookingOpensAt} />
        </Banner>
      ) : null;
    case "SALES_PAUSED":
      return (
        <Banner tone="warning" title="판매가 일시 중단되었습니다">
          {event.pauseReason && <p className="whitespace-pre-line">{event.pauseReason}</p>}
          <p>이미 예매한 표는 그대로 유효합니다.</p>
        </Banner>
      );
    case "SALES_CLOSED":
      return <Banner tone="neutral" title="예매가 끝났습니다" />;
    case "ENDED":
    case "SETTLED":
      return (
        <Banner tone="neutral" title="종료된 행사입니다">
          {event.endedOn && `${formatLongDate(event.endedOn)}에 마지막 ${event.type === "PERFORMANCE" ? "공연" : "행사"}이 끝났습니다.`}
        </Banner>
      );
    case "CANCELLED":
      return <Banner tone="neutral" title="취소된 행사입니다" />;
    default:
      return null;
  }
}
