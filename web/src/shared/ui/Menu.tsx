"use client";

import Link from "next/link";
import { useEffect, useId, useRef, useState, type CSSProperties, type MouseEvent, type ReactNode } from "react";
import { classNames } from "@/shared/lib/classNames";

export type MenuItem = {
  label: string;
  /** 이름 아래 작은 글 */
  description?: string;
  /** 지금 고른 것 */
  current?: boolean;
} & ({ href: string } | { onSelect: () => void });

type MenuProps = {
  /** 무엇의 메뉴인지 */
  label: string;
  items: readonly MenuItem[];
  /** 여는 버튼. 받은 값을 그대로 버튼에 넘긴다 */
  trigger: (button: { onClick: (event: MouseEvent<HTMLElement>) => void; "aria-expanded": boolean; "aria-controls": string }) => ReactNode;
  /** 버튼의 어느 쪽에 맞춰 펼칠지 */
  align?: "start" | "end";
};

const ITEM = "flex min-h-control-md w-full flex-col justify-center rounded-sm px-sm py-xs text-start text-body-medium text-text-primary hover:bg-bg-subtle";

/** 버튼과 메뉴 사이 */
const GAP = 4;

/**
 * 버튼을 누르면 펼쳐지는 메뉴 — 표의 줄 메뉴, 주최자 전환. 밖을 누르거나 Esc를 누르거나 화면을 스크롤하면 닫힌다.
 * 스크롤되는 표 안에서도 잘리지 않게 화면을 기준으로 놓는다.
 */
export function Menu({ label, items, trigger, align = "start" }: MenuProps) {
  const [open, setOpen] = useState(false);
  const [position, setPosition] = useState<CSSProperties>();
  const ref = useRef<HTMLDivElement>(null);
  const id = useId();

  useEffect(() => {
    if (!open) {
      return;
    }
    const closeOutside = (event: Event) => {
      if (event.target instanceof Node && !ref.current?.contains(event.target)) {
        setOpen(false);
      }
    };
    const closeOnEscape = (event: KeyboardEvent) => {
      if (event.key === "Escape") {
        setOpen(false);
        ref.current?.querySelector("button")?.focus();
      }
    };
    document.addEventListener("pointerdown", closeOutside);
    document.addEventListener("focusin", closeOutside);
    document.addEventListener("keydown", closeOnEscape);
    const openedAt = ref.current?.getBoundingClientRect().top;
    const closeOnMove = () => {
      if (ref.current?.getBoundingClientRect().top !== openedAt) {
        setOpen(false);
      }
    };
    window.addEventListener("scroll", closeOnMove, true);
    window.addEventListener("resize", closeOnMove);
    return () => {
      window.removeEventListener("scroll", closeOnMove, true);
      window.removeEventListener("resize", closeOnMove);
      document.removeEventListener("pointerdown", closeOutside);
      document.removeEventListener("focusin", closeOutside);
      document.removeEventListener("keydown", closeOnEscape);
    };
  }, [open]);

  function toggle(event: MouseEvent<HTMLElement>) {
    const button = event.currentTarget.getBoundingClientRect();
    const opensBelow = button.top + button.height / 2 < window.innerHeight / 2;
    setPosition({
      ...(opensBelow ? { top: button.bottom + GAP } : { bottom: window.innerHeight - button.top + GAP }),
      ...(align === "end" ? { right: document.documentElement.clientWidth - button.right } : { left: button.left }),
    });
    setOpen(!open);
  }

  return (
    <div ref={ref}>
      {trigger({ onClick: toggle, "aria-expanded": open, "aria-controls": id })}
      <ul
        id={id}
        aria-label={label}
        hidden={!open}
        style={position}
        className="fixed z-20 w-max min-w-[160px] rounded-md border border-border-default bg-bg-surface-raised p-2xs text-start shadow-overlay"
      >
        {items.map((item) => (
          <li key={"href" in item ? item.href : item.label}>
            {"href" in item ? (
              <Link href={item.href} aria-current={item.current ? "true" : undefined} onClick={() => setOpen(false)} className={ITEM}>
                <ItemText {...item} />
              </Link>
            ) : (
              <button
                type="button"
                onClick={() => {
                  setOpen(false);
                  item.onSelect();
                }}
                className={ITEM}
              >
                <ItemText {...item} />
              </button>
            )}
          </li>
        ))}
      </ul>
    </div>
  );
}

function ItemText({ label, description, current }: Pick<MenuItem, "label" | "description" | "current">) {
  return (
    <>
      <span className={classNames(current && "text-label-medium text-text-brand")}>{label}</span>
      {description && <span className="text-caption text-text-secondary">{description}</span>}
    </>
  );
}
