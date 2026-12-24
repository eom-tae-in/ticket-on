"use client";

import { Button } from "@/shared/ui/Button";
import { CheckboxField } from "@/shared/ui/CheckboxField";
import { RadioField } from "@/shared/ui/RadioField";
import { RadioGroup } from "@/shared/ui/RadioGroup";
import type { FloorPlan, SeatAttribute } from "./eventSetupApi";
import { commonValue } from "./seatEditorState";
import { describeSeats } from "@/shared/seatmap/describeSeats";
import { SeatExclusionField, type SeatExclusionFieldProps } from "./SeatExclusionField";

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
} & Omit<SeatExclusionFieldProps, "seats">;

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
      <SeatExclusionField
        seats={seats}
        sessions={sessions}
        staffSession={staffSession}
        onStaffSessionChange={onStaffSessionChange}
        exclusion={exclusion}
        onExclude={onExclude}
      />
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
