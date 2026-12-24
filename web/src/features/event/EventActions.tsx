import { QueryProvider } from "@/shared/api/QueryProvider";
import { Button, ButtonLink } from "@/shared/ui/Button";
import { eventBookingHref } from "@/shared/event/eventPages";
import type { PublicEvent } from "@/shared/event/loadEvent";
import { OpenAlertButton } from "./OpenAlertButton";
import { ShareButton } from "./ShareButton";

/** 화면 아래에 붙는 공유와 예매. 예매할 수 없으면 그 상태를 버튼 자리에 적는다 */
export function EventActions({ event }: { event: PublicEvent }) {
  const blocked = blockedLabel(event);
  const awaitingOpen = !event.preview && event.status === "AWAITING_OPEN";
  return (
    <div className="sticky bottom-0 flex items-center gap-xs border-t border-border-subtle bg-bg-surface px-lg py-sm">
      {!event.preview && <ShareButton title={event.title} variant="secondary" />}
      {awaitingOpen ? (
        <QueryProvider>
          <OpenAlertButton publicAddress={event.publicAddress} />
        </QueryProvider>
      ) : blocked ? (
        <Button fullWidth disabled>
          {blocked}
        </Button>
      ) : (
        <ButtonLink href={eventBookingHref(event.publicAddress)} fullWidth>
          예매하기
        </ButtonLink>
      )}
    </div>
  );
}

function blockedLabel({ preview, status, sessions }: PublicEvent): string | undefined {
  if (preview) {
    return "미리보기에서는 예매할 수 없습니다";
  }
  switch (status) {
    case "ON_SALE": {
      const open = sessions.filter((session) => session.status === "ON_SALE");
      if (open.length === 0) {
        return "예매 종료";
      }
      return open.every((session) => session.badge === "SOLD_OUT") ? "매진" : undefined;
    }
    case "SALES_PAUSED":
      return "판매 일시 중단";
    default:
      return "예매 종료";
  }
}
