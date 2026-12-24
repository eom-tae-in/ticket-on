import { ChevronRight, type LucideIcon } from "lucide-react";
import Link from "next/link";
import type { ReactNode } from "react";

type LinkRowProps = {
  href: string;
  title: string;
  caption?: string;
  icon?: LucideIcon;
  /** 제목 옆의 Badge */
  badge?: ReactNode;
};

/** Figma List Item(화살표) — 줄 전체가 다른 화면으로 가는 링크다 */
export function LinkRow({ href, title, caption, icon: Icon, badge }: LinkRowProps) {
  return (
    <Link href={href} className="flex min-h-5xl items-center gap-sm rounded-sm py-xs">
      {Icon && <Icon aria-hidden className="size-icon-lg shrink-0 text-icon-secondary" />}
      <span className="min-w-0 flex-1">
        <span className="flex flex-wrap items-center gap-xs">
          <span className="min-w-0 text-body-large break-words text-text-primary">{title}</span>
          {badge}
        </span>
        {caption && <span className="block text-caption text-text-secondary">{caption}</span>}
      </span>
      <ChevronRight aria-hidden className="size-icon-md shrink-0 text-icon-secondary" />
    </Link>
  );
}
