import { ChevronRight } from "lucide-react";
import type { ReactNode } from "react";

type ListRowProps = {
  title: string;
  caption?: string;
  /** 오른쪽 — Switch 같은 것 */
  trailing?: ReactNode;
};

/** Figma List Item — 값을 보이거나 오른쪽에 조작을 둔 줄. 다른 화면으로 가면 LinkRow, 창을 열면 ButtonRow를 쓴다 */
export function ListRow({ title, caption, trailing }: ListRowProps) {
  return (
    <div className="flex min-h-5xl items-center gap-sm py-xs">
      <RowText title={title} caption={caption} />
      {trailing}
    </div>
  );
}

type ButtonRowProps = Omit<ListRowProps, "trailing"> & { onClick: () => void; pending?: boolean };

/** Figma List Item(화살표) — 줄 전체를 누르면 창이 열리는 줄 */
export function ButtonRow({ title, caption, onClick, pending = false }: ButtonRowProps) {
  return (
    <button
      type="button"
      onClick={onClick}
      aria-busy={pending || undefined}
      className="flex min-h-5xl w-full items-center gap-sm rounded-sm py-xs text-start"
    >
      <RowText title={title} caption={caption} />
      <ChevronRight aria-hidden className="size-icon-md shrink-0 text-icon-secondary" />
    </button>
  );
}

function RowText({ title, caption }: Pick<ListRowProps, "title" | "caption">) {
  return (
    <span className="min-w-0 flex-1">
      <span className="block text-body-large break-words text-text-primary">{title}</span>
      {caption && <span className="block text-caption break-words text-text-secondary">{caption}</span>}
    </span>
  );
}
