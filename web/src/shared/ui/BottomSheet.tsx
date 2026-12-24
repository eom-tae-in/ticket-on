"use client";

import { X } from "lucide-react";
import { useEffect, useId, useRef, type ReactNode } from "react";
import { IconButton } from "./IconButton";

type BottomSheetProps = {
  open: boolean;
  title: string;
  children: ReactNode;
  /** 아래에 붙는 Button(large, fullWidth) */
  footer?: ReactNode;
  /** 닫기 버튼, Esc, 바깥을 눌렀을 때 부른다 */
  onClose: () => void;
};

/** Figma Bottom Sheet — 아래에서 올라오는 고르기 창. 열려 있는 동안 뒤 화면은 누를 수 없고 초점이 창 안에 머문다 */
export function BottomSheet({ open, title, children, footer, onClose }: BottomSheetProps) {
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
        onClose();
      }}
      onClick={(event) => event.target === event.currentTarget && onClose()}
      className="mx-auto mt-auto mb-0 w-full max-w-[480px] rounded-t-xl bg-bg-surface-raised text-text-primary shadow-sheet backdrop:bg-bg-scrim"
    >
      <div className="flex max-h-[80dvh] flex-col">
        <span aria-hidden className="mx-auto mt-xs h-2xs w-control-sm shrink-0 rounded-full bg-bg-muted" />
        <div className="flex items-center justify-between ps-lg pe-xs pt-xs">
          <h2 id={titleId} className="text-heading-medium">
            {title}
          </h2>
          <IconButton label="닫기" icon={<X aria-hidden className="size-icon-lg" />} onClick={onClose} />
        </div>
        <div className="overflow-y-auto px-lg py-xs">{children}</div>
        {footer && <div className="px-lg pt-xs pb-xl">{footer}</div>}
      </div>
    </dialog>
  );
}
