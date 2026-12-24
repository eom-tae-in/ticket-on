"use client";

import { useState, type ReactNode } from "react";
import { Button } from "./Button";
import { Dialog } from "./Dialog";

type ConfirmedButtonProps = {
  /** 버튼과, 묻는 창의 확인 버튼에 함께 쓰는 이름 */
  label: string;
  title: string;
  variant?: "primary" | "secondary" | "danger";
  pending?: boolean;
  disabled?: boolean;
  onConfirm: () => void;
  /** 누르면 일어나는 일 */
  children: ReactNode;
};

/** 무엇이 일어나는지 한 번 더 묻고 하는 버튼 */
export function ConfirmedButton({ label, title, variant = "primary", pending, disabled, onConfirm, children }: ConfirmedButtonProps) {
  const [open, setOpen] = useState(false);
  return (
    <>
      <Button variant={variant} size="medium" pending={pending} disabled={disabled} onClick={() => setOpen(true)}>
        {label}
      </Button>
      <Dialog
        open={open}
        title={title}
        onClose={() => setOpen(false)}
        actions={
          <>
            <Button variant="secondary" size="medium" onClick={() => setOpen(false)}>
              돌아가기
            </Button>
            <Button
              variant={variant === "danger" ? "danger" : "primary"}
              size="medium"
              onClick={() => {
                setOpen(false);
                onConfirm();
              }}
            >
              {label}
            </Button>
          </>
        }
      >
        {children}
      </Dialog>
    </>
  );
}
