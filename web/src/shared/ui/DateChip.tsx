import type { ComponentProps } from "react";
import { classNames } from "@/shared/lib/classNames";

type DateChipProps = Omit<ComponentProps<"button">, "className" | "children" | "aria-pressed" | "aria-label"> & {
  /** 화 */
  weekday: string;
  day: number;
  /** 화면을 읽어 주는 도구가 읽을 날짜. 3월 10일 (화) */
  label: string;
  selected?: boolean;
  /** 그날 고를 수 있는 회차가 없으면 까닭(매진, 마감). 그래도 눌러서 회차를 볼 수 있다 */
  unavailable?: string;
};

/** Figma Date Chip — 가로로 넘기며 고르는 날짜 */
export function DateChip({ weekday, day, label, selected = false, unavailable, ...rest }: DateChipProps) {
  return (
    <button
      {...rest}
      type="button"
      aria-pressed={selected}
      aria-label={unavailable ? `${label} ${unavailable}` : label}
      className={classNames(
        "flex h-[76px] w-[56px] shrink-0 flex-col items-center justify-center rounded-md border transition-colors",
        selected
          ? "border-border-brand bg-bg-brand text-text-on-brand"
          : classNames("border-border-default bg-bg-surface hover:bg-bg-subtle", unavailable ? "text-text-tertiary" : "text-text-primary"),
      )}
    >
      <span className={classNames("text-caption", !selected && !unavailable && "text-text-secondary")}>{weekday}</span>
      <span className="text-heading-medium">{day}</span>
      <span className={classNames("text-caption-strong", unavailable && !selected && "text-text-danger")}>{unavailable ?? "·"}</span>
    </button>
  );
}
