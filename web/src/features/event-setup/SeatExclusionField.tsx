import { formatSession } from "@/shared/lib/sessionTime";
import { Select } from "@/shared/ui/Select";
import { Switch } from "@/shared/ui/Switch";
import type { Seat, SessionStaffSeats } from "./eventSetupApi";
import type { SeatExclusion, StaffSession } from "./staffSeats";

export type SeatExclusionFieldProps = {
  /** 고른 좌석 */
  seats: readonly Seat[];
  /** 관계자석을 정할 수 있는 회차 */
  sessions: readonly SessionStaffSeats[];
  staffSession: StaffSession;
  onStaffSessionChange: (session: StaffSession) => void;
  exclusion: SeatExclusion;
  onExclude: (excluded: boolean) => void;
};

/** 고른 좌석을 어느 회차에서 판매 제외할지 정한다 */
export function SeatExclusionField({ seats, sessions, staffSession, onStaffSessionChange, exclusion, onExclude }: SeatExclusionFieldProps) {
  const allExcluded = seats.length > 0 && seats.every(({ seatId }) => exclusion.excludedInAll.has(seatId));
  const someExcluded = !allExcluded && seats.some(({ seatId }) => exclusion.excluded.has(seatId));

  return (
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
        <Switch label="판매 제외 (관계자석)" checked={allExcluded} disabled={sessions.length === 0 || seats.length === 0} onCheckedChange={onExclude} />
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
  );
}
