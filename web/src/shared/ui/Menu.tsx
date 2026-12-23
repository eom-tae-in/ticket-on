"use client";

import Link from "next/link";
import { useEffect, useId, useRef, useState, type ReactNode } from "react";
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
  trigger: (button: { onClick: () => void; "aria-expanded": boolean; "aria-controls": string }) => ReactNode;
  /** 버튼의 어느 쪽에 맞춰 펼칠지 */
  align?: "start" | "end";
};

const ITEM = "flex min-h-control-md w-full flex-col justify-center rounded-sm px-sm py-xs text-start text-body-medium text-text-primary hover:bg-bg-subtle";

/** 버튼을 누르면 펼쳐지는 메뉴 — 표의 줄 메뉴, 주최자 전환. 밖을 누르거나 Esc를 누르면 닫힌다 */
export function Menu({ label, items, trigger, align = "start" }: MenuProps) {
  const [open, setOpen] = useState(false);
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
    return () => {
      document.removeEventListener("pointerdown", closeOutside);
      document.removeEventListener("focusin", closeOutside);
      document.removeEventListener("keydown", closeOnEscape);
    };
  }, [open]);

  return (
    <div ref={ref} className="relative">
      {trigger({ onClick: () => setOpen(!open), "aria-expanded": open, "aria-controls": id })}
      <ul
        id={id}
        aria-label={label}
        hidden={!open}
        className={classNames(
          "absolute top-full z-20 mt-2xs w-max min-w-[160px] rounded-md border border-border-default bg-bg-surface-raised p-2xs shadow-overlay",
          align === "end" ? "end-none" : "start-none",
        )}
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
