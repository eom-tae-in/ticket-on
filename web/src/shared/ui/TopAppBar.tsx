import type { ReactNode } from "react";
import { classNames } from "@/shared/lib/classNames";
import { BackButton } from "./BackButton";

type TopAppBarProps = {
  /** 화면 제목. 한 줄이고 넘치면 말줄임한다. 제목이 본문에 있는 화면은 비운다 */
  title?: string;
  /** 링크로 바로 들어와 돌아갈 화면이 없을 때 뒤로 가기가 여는 주소. 없으면 뒤로 가기를 두지 않는다 */
  backHref?: string;
  /** 오른쪽 IconButton. 둘까지 */
  actions?: ReactNode;
};

/** Figma Top App Bar (Surface). 포스터 위에 얹는 Transparent는 행사 상세를 만들 때 더한다 */
export function TopAppBar({ title, backHref, actions }: TopAppBarProps) {
  return (
    <header className="flex h-[56px] w-full shrink-0 items-center gap-2xs border-b border-border-subtle bg-bg-surface px-2xs">
      {backHref && <BackButton fallbackHref={backHref} />}
      {title && <h1 className={classNames("min-w-0 flex-1 truncate text-heading-small text-text-primary", !backHref && "ps-md")}>{title}</h1>}
      {actions && <div className="ms-auto flex gap-2xs">{actions}</div>}
    </header>
  );
}
