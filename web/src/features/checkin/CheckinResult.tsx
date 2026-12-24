import { CircleCheck, CircleX, TriangleAlert, type LucideIcon } from "lucide-react";
import { classNames } from "@/shared/lib/classNames";
import { Button } from "@/shared/ui/Button";
import type { EntryJudgement } from "./checkinApi";

/** 화면에 보일 결과. 서버에 닿지 못해 판정이 없을 때도 같은 모양으로 알린다 */
export type ShownResult = Pick<EntryJudgement, "signal" | "title" | "message" | "headline" | "detail" | "canForce">;

const SIGNALS: Record<ShownResult["signal"], { icon: LucideIcon; tone: string }> = {
  PASS: { icon: CircleCheck, tone: "bg-bg-success text-text-on-success" },
  WARNING: { icon: TriangleAlert, tone: "bg-bg-warning text-text-on-warning" },
  BLOCK: { icon: CircleX, tone: "bg-bg-danger text-text-on-danger" },
};

type CheckinResultProps = {
  result: ShownResult;
  /** 맨 아래 작은 안내 */
  hint?: string;
  forcing: boolean;
  onForce: () => void;
};

/** Figma Check-in Result — 색과 아이콘, 문장으로 알린다. 이름은 나오지 않는다 */
export function CheckinResult({ result, hint, forcing, onForce }: CheckinResultProps) {
  const { icon: Icon, tone } = SIGNALS[result.signal];
  const passed = result.signal === "PASS";
  // 경고에는 자리보다 "최초 입장 12:41"이 판단에 쓰인다
  const note = result.message ?? result.detail;

  return (
    <div
      role="alert"
      className={classNames("flex flex-1 flex-col items-center justify-center gap-sm p-2xl text-center", tone)}
    >
      <Icon aria-hidden strokeWidth={1.25} className="size-5xl shrink-0" />
      <p className="text-display-medium">{result.title}</p>
      {result.headline && <p className={passed ? "text-display-seat" : "text-display-large"}>{result.headline}</p>}
      {note && <p className="text-heading-medium">{note}</p>}
      {result.canForce && (
        <div className="w-full max-w-[480px] pt-md">
          <Button variant="secondary" fullWidth pending={forcing} onClick={onForce}>
            그래도 입장 처리
          </Button>
        </div>
      )}
      {hint && <p className="text-caption opacity-80">{hint}</p>}
    </div>
  );
}
