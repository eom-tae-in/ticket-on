"use client";

import { useQuery } from "@tanstack/react-query";
import { checkinSetupPage, staffSeatsPage } from "@/shared/navigation/organizerPages";
import { ButtonLink } from "@/shared/ui/Button";
import { SummaryRow } from "@/shared/ui/SummaryRow";
import type { EditPhase } from "./editPhase";
import { eventPartKey, getSchedule, type EventPath } from "./eventSetupApi";
import { StepSection } from "./SetupFrame";
import { setupPage } from "./setupSteps";

/** 예매가 열린 뒤에 붙는 조건(docs/04 "예매가 열린 뒤 수정 범위") */
const RULES = [
  { label: "가격", rule: "바꿀 수 있음 — 새 예매부터 적용, 이미 산 표는 그대로" },
  { label: "회차 추가 · 빈 블록 추가", rule: "가능" },
  { label: "회차 일시", rule: "지금은 바꿀 수 없음 — 산 분께 알림과 공제 면제가 함께 나가야 함" },
  { label: "회차 · 구역 삭제", rule: "티켓(예매·초대권)이 있으면 불가" },
  { label: "좌석 배치도", rule: "티켓이 걸린 좌석은 옮기거나 지울 수 없음 · 블록 이름은 바꿀 수 있음" },
  { label: "판매 제외 좌석", rule: "회차마다 자유 — 팔린 좌석은 제외 불가 · 초대권 좌석은 제외를 풀 수 없음" },
  { label: "정원 (수량형)", rule: "늘리기만" },
  { label: "입구 · 검표 계정", rule: "언제든 — 판매가 끝난 뒤에도" },
];

type StructureSectionProps = { path: EventPath; phase: Exclude<EditPhase, "draft"> };

/** 행사 구성 — 가격·회차·좌석은 각자의 화면에서 고친다 */
export function StructureSection({ path: { organizerId, eventId }, phase }: StructureSectionProps) {
  const path = { organizerId, eventId };
  const schedule = useQuery({ queryKey: eventPartKey(path, "schedule"), queryFn: () => getSchedule(path) });
  if (phase === "past") {
    return null;
  }

  const editsAll = phase !== "closed";
  const lacksEndTime = schedule.data?.sessionMode === "TIMED" && schedule.data.dates.some(({ sessions }) => sessions.some(({ endTime }) => !endTime));
  const links = [
    editsAll && { label: "회차 고치기", href: setupPage(organizerId, eventId, "SCHEDULE") },
    !editsAll && lacksEndTime && { label: "회차 종료 시각 적기", href: setupPage(organizerId, eventId, "SCHEDULE") },
    editsAll && { label: "좌석·구역 고치기", href: setupPage(organizerId, eventId, "SEATING") },
    editsAll && { label: "가격·할인 고치기", href: setupPage(organizerId, eventId, "PRICING") },
    editsAll && { label: "관계자석 정하기", href: staffSeatsPage(organizerId, eventId) },
    { label: "입구·검표 계정", href: checkinSetupPage(organizerId, eventId) },
  ].filter((link) => !!link);

  return (
    <StepSection
      title="행사 구성"
      description={phase === "open" ? "가격·회차·좌석은 각 화면에서 고칩니다. 판매 중에는 아래 조건이 붙습니다." : "가격·회차·좌석은 각 화면에서 고칩니다."}
    >
      <div className="flex flex-wrap gap-xs">
        {links.map(({ label, href }) => (
          <ButtonLink key={label} href={href} variant="secondary" size="medium">
            {label}
          </ButtonLink>
        ))}
      </div>
      {phase === "open" && (
        <dl className="flex flex-col gap-2xs">
          {RULES.map(({ label, rule }) => (
            <SummaryRow key={label} label={label} wrap>
              {rule}
            </SummaryRow>
          ))}
        </dl>
      )}
    </StepSection>
  );
}
