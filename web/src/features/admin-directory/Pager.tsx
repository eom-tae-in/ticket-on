import { formatNumber } from "@/shared/lib/money";
import { Button } from "@/shared/ui/Button";

type PagerProps = { page: number; pageSize: number; total: number; onChange: (page: number) => void };

/** 표 아래의 앞뒤 넘기기. 한 쪽에 다 들어가면 보이지 않는다 */
export function Pager({ page, pageSize, total, onChange }: PagerProps) {
  const last = Math.ceil(total / pageSize);
  if (last <= 1) {
    return null;
  }
  return (
    <nav aria-label="쪽 넘기기" className="flex items-center justify-center gap-md">
      <Button variant="secondary" size="medium" disabled={page <= 1} onClick={() => onChange(page - 1)}>
        이전
      </Button>
      <span className="text-body-medium text-text-secondary tabular-nums">
        {formatNumber(page)} / {formatNumber(last)}
      </span>
      <Button variant="secondary" size="medium" disabled={page >= last} onClick={() => onChange(page + 1)}>
        다음
      </Button>
    </nav>
  );
}
