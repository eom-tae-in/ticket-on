"use client";

import { Button } from "@/shared/ui/Button";
import { CheckboxField } from "@/shared/ui/CheckboxField";
import { RadioField } from "@/shared/ui/RadioField";
import { RadioGroup } from "@/shared/ui/RadioGroup";
import { Select } from "@/shared/ui/Select";
import { Switch } from "@/shared/ui/Switch";
import type { FloorPlan, SeatAttribute, SessionStaffSeats } from "./eventSetupApi";
import { formatSession } from "./prices";
import { commonValue } from "./seatEditorState";
import { describeSeats } from "./seatSelection";
import type { SeatExclusion, StaffSession } from "./staffSeats";

const ATTRIBUTES: { attribute: Exclude<SeatAttribute, "GENERAL">; label: string }[] = [
  { attribute: "WHEELCHAIR", label: "휠체어석" },
  { attribute: "RESTRICTED_VIEW", label: "시야 제한석" },
];

type SeatPanelProps = {
  plan: FloorPlan;
  selectedSeats: ReadonlySet<number>;
  onAssign: (zoneId: number | null) => void;
  onChangeAttribute: (attribute: SeatAttribute) => void;
  onActivate: (active: boolean) => void;
  onAddZone: () => void;
  /** 관계자석을 정할 수 있는 회차 */
  sessions: readonly SessionStaffSeats[];
  staffSession: StaffSession;
  onStaffSessionChange: (session: StaffSession) => void;
  exclusion: SeatExclusion;
  onExclude: (excluded: boolean) => void;
};

/** 고른 좌석에 구역과 속성을 정한다. 누르는 순간 저장한다 */
export function SeatPanel({
  plan,
  selectedSeats,
  onAssign,
  onChangeAttribute,
  onActivate,
  onAddZone,
  sessions,
  staffSession,
  onStaffSessionChange,
  exclusion,
  onExclude,
}: SeatPanelProps) {
  const seats = plan.blocks.flatMap((block) => block.seats).filter(({ seatId }) => selectedSeats.has(seatId));
  const zoneId = commonValue(seats, (seat) => seat.zoneId ?? null);
  const attribute = commonValue(seats, (seat) => seat.attribute);
  const hasRemoved = seats.some(({ active }) => !active);
  const hasActive = seats.some(({ active }) => active);
  const allExcluded = seats.every(({ seatId }) => exclusion.excludedInAll.has(seatId));
  const someExcluded = !allExcluded && seats.some(({ seatId }) => exclusion.excluded.has(seatId));
  const designatedZones = plan.zones.filter(({ kind }) => kind === "DESIGNATED");

  return (
    <section aria-label="선택한 좌석" className="flex flex-col gap-md">
      <div className="flex flex-col gap-xs">
        <h2 aria-live="polite" className="text-heading-small text-text-primary">
          선택한 좌석 {seats.length}석
        </h2>
        <p className="line-clamp-3 text-body-small text-text-secondary">{describeSeats(plan.blocks, selectedSeats)}</p>
      </div>
      {designatedZones.length > 0 ? (
        <RadioGroup label="구역" stacked>
          {designatedZones.map((zone) => (
            <RadioField
              key={zone.zoneId}
              name="zone"
              label={zone.name}
              checked={zoneId === zone.zoneId}
              onChange={() => onAssign(zone.zoneId)}
            />
          ))}
          <RadioField name="zone" label="정하지 않음" checked={zoneId === null} onChange={() => onAssign(null)} />
        </RadioGroup>
      ) : (
        <div className="flex flex-col items-start gap-xs">
          <p className="text-body-small text-text-secondary">먼저 구역을 더하면 고른 좌석을 그 구역으로 칠할 수 있습니다.</p>
          <Button size="medium" onClick={onAddZone}>
            지정형 구역 추가
          </Button>
        </div>
      )}
      <div className="flex flex-col gap-xs">
        <div className="flex items-center gap-md">
          <div className="min-w-0 flex-1">
            <h3 className="text-label-medium text-text-primary">판매 제외 (관계자석)</h3>
            <p className="text-caption text-text-secondary">
              {sessions.length === 0
                ? "2단계에서 회차를 넣으면 정할 수 있습니다."
                : someExcluded
                  ? "고른 좌석 가운데 일부만 판매 제외입니다. 켜면 모두 뺍니다."
                  : "초대권에만 씁니다. 회차마다 따로 정할 수 있습니다."}
            </p>
          </div>
          <Switch label="판매 제외 (관계자석)" checked={allExcluded} disabled={sessions.length === 0} onCheckedChange={onExclude} />
        </div>
        {sessions.length > 1 && (
          <Select
            size="medium"
            label="판매 제외를 정할 회차"
            value={String(staffSession)}
            options={[
              { value: "all", label: "전 회차" },
              ...sessions.map((session) => ({ value: String(session.sessionId), label: formatSession(session) })),
            ]}
            onChange={(event) => onStaffSessionChange(event.target.value === "all" ? "all" : Number(event.target.value))}
          />
        )}
      </div>
      <fieldset>
        <legend className="text-label-medium text-text-primary">좌석 속성</legend>
        {ATTRIBUTES.map(({ attribute: option, label }) => (
          <CheckboxField
            key={option}
            label={label}
            checked={attribute === option}
            indeterminate={attribute === undefined && seats.some((seat) => seat.attribute === option)}
            onChange={() => onChangeAttribute(attribute === option ? "GENERAL" : option)}
          />
        ))}
      </fieldset>
      <div className="flex flex-wrap gap-xs">
        {hasActive && (
          <Button variant="secondary" size="medium" onClick={() => onActivate(false)}>
            자리 지우기
          </Button>
        )}
        {hasRemoved && (
          <Button variant="secondary" size="medium" onClick={() => onActivate(true)}>
            자리 되살리기
          </Button>
        )}
      </div>
      <p className="text-caption text-text-secondary">통로나 기둥이 있는 자리를 지웁니다. 다른 좌석의 번호는 그대로입니다.</p>
    </section>
  );
}
