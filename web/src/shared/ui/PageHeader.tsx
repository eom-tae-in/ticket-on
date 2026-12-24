import type { ReactNode } from "react";

type PageHeaderProps = {
  title: string;
  description?: ReactNode;
  /** 제목 위 자리 표시 — 처리 목록 / 주최자 신청 */
  breadcrumb?: ReactNode;
  /** 오른쪽 Button(medium). 주요 행동 하나는 맨 오른쪽 */
  actions?: ReactNode;
};

/** Figma Page Header — 주최·관리자 데스크톱 화면의 제목 줄 */
export function PageHeader({ title, description, breadcrumb, actions }: PageHeaderProps) {
  return (
    <header className="flex flex-wrap items-end justify-between gap-md pb-3xl">
      <div className="flex min-w-0 flex-col gap-2xs">
        {breadcrumb && <div className="mb-md text-caption text-text-tertiary">{breadcrumb}</div>}
        <h1 className="text-heading-xl text-text-primary">{title}</h1>
        {description && <p className="text-body-medium text-text-secondary">{description}</p>}
      </div>
      {actions && <div className="flex flex-wrap gap-xs">{actions}</div>}
    </header>
  );
}
