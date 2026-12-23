"use client";

import type { LucideIcon } from "lucide-react";
import Link from "next/link";
import { usePathname } from "next/navigation";
import type { ReactNode } from "react";
import { classNames } from "@/shared/lib/classNames";

type SidebarProps = {
  /** 메뉴의 이름 — 주최 메뉴, 관리자 메뉴 */
  label: string;
  /** 로고 아래, 지금 누구로 보고 있는지 */
  identity?: ReactNode;
  /** 맨 아래에 두는 것 — 로그아웃 */
  footer?: ReactNode;
  /** SidebarItem */
  children: ReactNode;
};

/** Figma Sidebar — 주최·관리자 화면 왼쪽 메뉴. 좁은 화면에서는 위쪽에 놓인다 */
export function Sidebar({ label, identity, footer, children }: SidebarProps) {
  return (
    <aside className="flex shrink-0 flex-col gap-2xs border-b border-border-default bg-bg-surface px-md py-xl lg:sticky lg:top-0 lg:h-dvh lg:w-[240px] lg:border-e lg:border-b-0">
      <div className="px-sm">
        <Logo />
      </div>
      {identity && <div className="mt-sm">{identity}</div>}
      <nav aria-label={label} className="mt-sm flex flex-1 flex-col gap-2xs overflow-y-auto">
        {children}
      </nav>
      {footer}
    </aside>
  );
}

/** 글자로 쓴 로고 */
export function Logo() {
  return (
    <p className="text-heading-large text-text-primary">
      ticket-<span className="text-text-brand">on</span>
    </p>
  );
}

const ITEM = "flex h-[40px] w-full items-center gap-sm rounded-sm px-sm text-start";
const DEFAULT_ITEM = "text-body-medium text-text-secondary hover:bg-bg-subtle";

type SidebarItemProps = {
  icon: LucideIcon;
  children: ReactNode;
  /** 오른쪽 끝 숫자 — 처리할 일의 수 */
  count?: number;
};

/** Figma Sidebar Item — 지금 화면이나 그 아래 화면이면 고른 모양 */
export function SidebarItem({ href, icon: Icon, count, children }: SidebarItemProps & { href: string }) {
  const pathname = usePathname();
  const selected = pathname === href || pathname.startsWith(`${href}/`);

  return (
    <Link
      href={href}
      aria-current={selected ? "page" : undefined}
      className={classNames(ITEM, selected ? "bg-bg-brand-subtle text-label-medium text-text-brand" : DEFAULT_ITEM)}
    >
      <Icon aria-hidden className={classNames("size-icon-md shrink-0", selected ? "text-icon-brand" : "text-icon-secondary")} />
      <span className="min-w-0 flex-1 truncate">{children}</span>
      {count !== undefined && <span className="text-caption-strong text-text-tertiary">{count}</span>}
    </Link>
  );
}

/** 화면을 옮기지 않고 바로 하는 일 — 로그아웃 */
export function SidebarButton({ icon: Icon, onClick, children }: SidebarItemProps & { onClick: () => void }) {
  return (
    <button type="button" onClick={onClick} className={classNames(ITEM, DEFAULT_ITEM)}>
      <Icon aria-hidden className="size-icon-md shrink-0 text-icon-secondary" />
      {children}
    </button>
  );
}
