import { Accessibility, Check, EyeOff } from "lucide-react";
import { memo, type CSSProperties } from "react";
import { classNames } from "@/shared/lib/classNames";

export type SeatState = "available" | "selected" | "unavailable";

type SeatProps = {
  seatId: number;
  state: SeatState;
  attribute?: "GENERAL" | "WHEELCHAIR" | "RESTRICTED_VIEW";
  /** 주최자가 고른 구역 색(#RRGGBB) */
  color: string;
  /** 구역과 가격, 속성. 좌석 번호는 관객에게 보이지 않는다(docs/02) */
  label: string;
  /** 다른 구역만 보고 있어 흐리게 둔다 */
  dimmed?: boolean;
  /** Tab으로 들어오는 좌석. 나머지는 화살표로 옮긴다 */
  focusable?: boolean;
  /** 블록을 돌린 각도. 그림은 바로 세운다 */
  angleDegrees?: number;
  style?: CSSProperties;
};

const ICONS = { WHEELCHAIR: Accessibility, RESTRICTED_VIEW: EyeOff, GENERAL: undefined };

/** Figma Seat — 누르면 고르고 다시 누르면 놓는다. 수백 개를 그리므로 누름은 감싸는 배치도가 data-seat-id로 받는다 */
export const Seat = memo(function Seat({
  seatId,
  state,
  attribute = "GENERAL",
  color,
  label,
  dimmed = false,
  focusable = false,
  angleDegrees = 0,
  style,
}: SeatProps) {
  const Icon = state === "selected" ? Check : state === "available" ? ICONS[attribute] : undefined;
  const rotated = angleDegrees !== 0;

  return (
    <button
      type="button"
      data-seat-id={seatId}
      aria-pressed={state === "selected"}
      aria-disabled={state === "unavailable" || dimmed || undefined}
      aria-label={state === "unavailable" ? `${label}, 선택할 수 없음` : label}
      tabIndex={focusable ? 0 : -1}
      className={classNames(
        "flex size-seat items-center justify-center rounded-t-sm rounded-b-xs text-icon-inverse",
        state === "selected" && "bg-seat-selected text-seat-on-selected",
        state === "unavailable" && "cursor-not-allowed bg-seat-unavailable",
        dimmed && "opacity-20",
      )}
      style={{
        ...style,
        ...(state === "available" && { backgroundColor: color }),
        ...(rotated && { transform: `rotate(${angleDegrees}deg)` }),
      }}
    >
      {Icon && <Icon aria-hidden className="size-icon-sm" style={rotated ? { transform: `rotate(${-angleDegrees}deg)` } : undefined} />}
    </button>
  );
});
