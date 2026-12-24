"use client";

import { useState } from "react";
import { classNames } from "@/shared/lib/classNames";
import { formatMonthDayWeekday } from "@/shared/lib/koreanTime";
import { formatSessionTime } from "@/shared/lib/sessionTime";
import { Button } from "@/shared/ui/Button";
import { PageSection } from "@/shared/layout/PageSection";
import type { PublicEvent } from "@/shared/event/loadEvent";

type Session = PublicEvent["sessions"][number];

/** 처음에 보이는 회차 수. 한 줄 더 있을 뿐이면 접지 않는다 */
const COLLAPSED_COUNT = 4;

/** 회차마다의 날짜와 출연, 잔여 */
export function EventSessions({ sessions, awaitingOpen, unit }: { sessions: Session[]; awaitingOpen: boolean; unit: "석" | "장" }) {
  const [expanded, setExpanded] = useState(false);
  const collapsed = !expanded && sessions.length > COLLAPSED_COUNT + 1;
  const hasPerformers = sessions.some((session) => session.performers);

  return (
    <PageSection title="회차" caption={hasPerformers ? "캐스팅을 보고 고르세요" : undefined}>
      <ul>
        {(collapsed ? sessions.slice(0, COLLAPSED_COUNT) : sessions).map((session) => {
          const state = stateOf(session, awaitingOpen, unit);
          return (
            <li key={session.sessionId} className="flex min-h-5xl items-center justify-between gap-md py-xs">
              <span className="min-w-0">
                <span className="block text-body-large text-text-primary">
                  {formatMonthDayWeekday(session.date)} {formatSessionTime(session)}
                </span>
                {session.performers && <span className="block text-caption text-text-secondary">{session.performers}</span>}
              </span>
              <span className={classNames("shrink-0 text-body-medium", state.className)}>{state.label}</span>
            </li>
          );
        })}
      </ul>
      {collapsed && (
        <Button variant="secondary" size="medium" fullWidth onClick={() => setExpanded(true)}>
          전체 {sessions.length}회차 보기
        </Button>
      )}
    </PageSection>
  );
}

function stateOf({ status, badge, remaining }: Session, awaitingOpen: boolean, unit: string): { label: string; className: string } {
  const unavailable = "text-text-tertiary";
  switch (status) {
    case "CANCELLED":
      return { label: "취소", className: unavailable };
    case "ENDED":
      return { label: "종료", className: unavailable };
    case "SALES_CLOSED":
      return { label: "예매 마감", className: unavailable };
    case "ON_SALE":
      if (awaitingOpen) {
        return { label: "오픈 전", className: unavailable };
      }
      if (badge === "SOLD_OUT") {
        return { label: "매진", className: unavailable };
      }
      return {
        label: remaining == null ? "" : `잔여 ${remaining.toLocaleString("ko-KR")}${unit}`,
        className: badge === "ALMOST_SOLD_OUT" ? "text-text-warning" : "text-text-secondary",
      };
  }
}
