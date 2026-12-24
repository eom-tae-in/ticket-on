"use client";

import { useEffect, useId, useRef, type ReactNode } from "react";

type DialogProps = {
  open: boolean;
  title: string;
  children?: ReactNode;
  /** 왼쪽 취소, 오른쪽 확인 순서의 Button(medium) 둘. 확인 글자는 동사로 쓴다(발권하기, 회차 취소하기). 본문에 버튼이 있으면 비운다 */
  actions: ReactNode;
  /** Esc를 눌렀을 때도 부른다. 없으면 버튼으로 골라야만 닫힌다 */
  onClose?: () => void;
};

/** Figma Dialog — 확인 창. 열려 있는 동안 뒤 화면은 누를 수 없고 초점이 창 안에 머문다 */
export function Dialog({ open, title, children, actions, onClose }: DialogProps) {
  const ref = useRef<HTMLDialogElement>(null);
  const titleId = useId();

  useEffect(() => {
    const dialog = ref.current;
    if (!open || !dialog) {
      return;
    }
    dialog.showModal();
    // 창을 연 채로 다른 화면으로 옮기면 이전 화면은 숨은 채 남는다. 닫지 않으면 새 화면까지 누를 수 없다
    return () => dialog.close();
  }, [open]);

  return (
    <dialog
      ref={ref}
      aria-labelledby={titleId}
      onCancel={(event) => {
        event.preventDefault();
        onClose?.();
      }}
      onKeyDown={(event) => {
        // cancel만 막으면 Esc를 이어 눌렀을 때 브라우저가 창을 닫는다
        if (!onClose && event.key === "Escape") {
          event.preventDefault();
        }
      }}
      className="m-auto w-[320px] max-w-full rounded-lg bg-bg-surface-raised text-text-primary shadow-modal backdrop:bg-bg-scrim md:w-[480px]"
    >
      <div className="flex flex-col gap-md p-xl">
        <h2 id={titleId} className="text-heading-large">
          {title}
        </h2>
        {children && <div className="text-body-medium text-text-secondary">{children}</div>}
        <div className="flex gap-xs empty:hidden *:flex-1 md:justify-end md:*:flex-none">{actions}</div>
      </div>
    </dialog>
  );
}
