import type { LucideIcon } from "lucide-react";
import type { ReactNode } from "react";

type EmptyStateProps = {
  icon: LucideIcon;
  title: string;
  /** 화면에 이것만 있으면 1, 다른 제목 아래에 놓이면 2 */
  headingLevel?: 1 | 2;
  description?: ReactNode;
  /** 다음 행동 — Button(secondary, medium)이나 ButtonLink. 여럿이면 아래로 쌓인다 */
  action?: ReactNode;
};

/** Figma Empty State — 무엇이 없는지(또는 끝났는지)와 다음 행동 */
export function EmptyState({ icon: Icon, title, headingLevel = 2, description, action }: EmptyStateProps) {
  const Heading = headingLevel === 1 ? "h1" : "h2";
  return (
    <div className="flex w-full flex-col items-center gap-sm px-xl py-3xl text-center">
      <span className="flex size-5xl items-center justify-center rounded-full bg-bg-subtle">
        <Icon aria-hidden className="size-icon-xl text-icon-secondary" />
      </span>
      <Heading className="text-heading-small text-text-primary">{title}</Heading>
      {description && <div className="text-body-medium text-text-secondary">{description}</div>}
      {action && <div className="flex flex-col items-center gap-xs">{action}</div>}
    </div>
  );
}
