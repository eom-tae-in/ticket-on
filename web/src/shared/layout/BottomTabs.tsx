"use client";

import { Bell, House, Ticket, UserRound, type LucideIcon } from "lucide-react";
import Link from "next/link";
import { usePathname } from "next/navigation";
import { classNames } from "@/shared/lib/classNames";
import { MY_TICKETS_HREF } from "@/shared/navigation/bookingPages";
import { MY_HREF, MY_NOTIFICATIONS_HREF } from "@/shared/navigation/myPages";

const TABS: readonly { label: string; href: string; icon: LucideIcon }[] = [
  { label: "홈", href: "/", icon: House },
  { label: "내 티켓", href: MY_TICKETS_HREF, icon: Ticket },
  { label: "알림", href: MY_NOTIFICATIONS_HREF, icon: Bell },
  { label: "마이", href: MY_HREF, icon: UserRound },
];

/**
 * Figma Tab Bar — 관객의 네 화면을 옮긴다. 화면의 맨 아래에 두면 스크롤해도 보인다.
 *
 * 새 알림이 있어도 숫자를 달지 않는다(docs/12).
 */
export function BottomTabs() {
  const pathname = usePathname();
  return (
    <nav
      aria-label="주요 화면"
      className="sticky bottom-0 z-10 mt-auto flex border-t border-border-subtle bg-bg-surface pb-[env(safe-area-inset-bottom)]"
    >
      {TABS.map(({ label, href, icon: Icon }) => {
        const selected = pathname === href;
        return (
          <Link
            key={href}
            href={href}
            aria-current={selected ? "page" : undefined}
            className={classNames(
              "flex h-5xl flex-1 flex-col items-center justify-center gap-2xs text-label-small",
              selected ? "text-text-brand" : "text-text-secondary",
            )}
          >
            <Icon aria-hidden className="size-icon-lg" />
            {label}
          </Link>
        );
      })}
    </nav>
  );
}
