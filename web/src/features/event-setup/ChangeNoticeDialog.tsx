import { formatNumber } from "@/shared/lib/money";
import { Button } from "@/shared/ui/Button";
import { Dialog } from "@/shared/ui/Dialog";
import type { ChangeNotice, ChangeNoticeQuestion } from "./changeNotice";

const TARGET_NAMES: Record<ChangeNoticeQuestion["changes"][number]["target"], string> = {
  TITLE: "제목",
  INTRODUCTION: "소개",
  POSTER: "포스터",
  BLOCK_NAME: "블록 이름",
};

type ChangeNoticeDialogProps = { question: ChangeNoticeQuestion; onAnswer: (notice: ChangeNotice) => void };

/** 변경 사항을 예매자에게 알릴지 — 반사적으로 누르지 않게 기본 선택이 없고, 둘 중 하나를 골라야 닫힌다 */
export function ChangeNoticeDialog({ question: { changes, audienceCount }, onAnswer }: ChangeNoticeDialogProps) {
  return (
    <Dialog
      open
      title="변경 사항을 예매자에게 알릴까요?"
      actions={
        <>
          <Button variant="secondary" size="medium" onClick={() => onAnswer("DO_NOT_NOTIFY")}>
            알리지 않음
          </Button>
          <Button variant="secondary" size="medium" onClick={() => onAnswer("NOTIFY")}>
            알리기
          </Button>
        </>
      }
    >
      <div className="flex flex-col gap-md">
        <ul className="flex max-h-[40dvh] flex-col gap-md overflow-y-auto">
          {changes.map(({ target, before, after }) => (
            <li key={target} className="flex flex-col gap-2xs">
              <span className="text-label-small text-text-secondary">{TARGET_NAMES[target]}</span>
              {target === "POSTER" ? (
                <span className="text-text-primary">새 그림으로 바꿉니다</span>
              ) : (
                <>
                  <del className="break-words whitespace-pre-line text-text-tertiary">{before}</del>
                  <ins className="break-words whitespace-pre-line text-text-primary no-underline">{after}</ins>
                </>
              )}
            </li>
          ))}
        </ul>
        <p>예매자 {formatNumber(audienceCount)}명에게 이메일과 문자가 발송됩니다.</p>
      </div>
    </Dialog>
  );
}
