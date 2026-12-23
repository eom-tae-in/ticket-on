import type { LucideIcon } from "lucide-react";
import type { ReactNode } from "react";

type EmptyStateProps = {
  icon: LucideIcon;
  title: string;
  description?: ReactNode;
  /** 다음 행동 — Button(secondary, medium)이나 ButtonLink. 여럿이면 아래로 쌓인다 */
  action?: ReactNode;
};

/** Figma Empty State — 무엇이 없는지(또는 끝났는지)와 다음 행동 */
export function EmptyState({ icon: Icon, title, description, action }: EmptyStateProps) {
  return (
    <div className="flex w-full flex-col items-center gap-sm px-xl py-3xl text-center">
      <span className="flex size-5xl items-center justify-center rounded-full bg-bg-subtle">
        <Icon aria-hidden className="size-icon-xl text-icon-secondary" />
      </span>
      <h2 className="text-heading-small text-text-primary">{title}</h2>
      {description && <div className="text-body-medium text-text-secondary">{description}</div>}
      {action && <div className="flex flex-col items-center gap-xs">{action}</div>}
    </div>
  );
}
