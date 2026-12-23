import { Timer as TimerIcon } from "lucide-react";
import { classNames } from "@/shared/lib/classNames";

/** 이만큼 남으면 눈에 띄게 바꾼다 (docs/06 "표시와 만료") */
const WARNING_SECONDS = 2 * 60;

/** Figma Timer — 자리를 잡아 두는 남은 시간. 2분 남은 순간과 끝난 순간만 소리 내어 알린다 */
export function Timer({ secondsLeft }: { secondsLeft: number }) {
  const expired = secondsLeft <= 0;
  const warning = !expired && secondsLeft <= WARNING_SECONDS;
  const clock = `${String(Math.floor(secondsLeft / 60)).padStart(2, "0")}:${String(secondsLeft % 60).padStart(2, "0")}`;

  return (
    <span className="shrink-0">
      <span
        role="timer"
        className={classNames(
          "inline-flex h-icon-xl items-center gap-2xs rounded-full px-sm text-label-medium",
          expired
            ? "bg-bg-danger-subtle text-text-danger"
            : warning
              ? "bg-bg-warning text-text-on-warning"
              : "bg-bg-subtle text-text-primary",
        )}
      >
        <TimerIcon aria-hidden className="size-icon-sm shrink-0" />
        {expired ? (
          "시간 초과"
        ) : (
          <>
            <span className="font-mono text-code-medium">{clock}</span> 남음
          </>
        )}
      </span>
      <span role="status" className="sr-only">
        {warning && "2분 남았습니다"}
      </span>
    </span>
  );
}
