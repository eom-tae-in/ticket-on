import type { BadgeTone } from "@/shared/ui/Badge";
import type { EventType, ListedEvent } from "./eventSetupApi";

export const EVENT_TYPE_NAMES: Record<EventType, string> = {
  PERFORMANCE: "공연",
  EXHIBITION: "전시",
  FESTIVAL: "페스티벌",
};

export const EVENT_STATUSES: Record<ListedEvent["status"], { name: string; tone: BadgeTone }> = {
  DRAFT: { name: "작성 중", tone: "neutral" },
  AWAITING_OPEN: { name: "판매 대기", tone: "info" },
  ON_SALE: { name: "판매 중", tone: "success" },
  SALES_PAUSED: { name: "판매 중단", tone: "warning" },
  SALES_CLOSED: { name: "판매 종료", tone: "neutral" },
  ENDED: { name: "행사 종료", tone: "neutral" },
  SETTLED: { name: "정산 완료", tone: "neutral" },
  CANCELLED: { name: "취소됨", tone: "danger" },
};
