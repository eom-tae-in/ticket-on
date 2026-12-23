"use client";

import { CircleAlert, CircleCheck, Info } from "lucide-react";
import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from "react";

export type ToastTone = "default" | "success" | "error";

type Toast = { id: number; message: string; tone: ToastTone };

const ICONS = { default: Info, success: CircleCheck, error: CircleAlert };
const VISIBLE_MILLISECONDS = 4000;

const ToastContext = createContext<((message: string, tone?: ToastTone) => void) | undefined>(undefined);

/** 짧은 결과 알림을 띄우는 함수. `const showToast = useToast(); showToast("공유 링크를 복사했습니다")` */
export function useToast() {
  const showToast = useContext(ToastContext);
  if (!showToast) {
    throw new Error("ToastProvider 안에서만 쓸 수 있습니다");
  }
  return showToast;
}

/** Figma Toast — 한 번에 하나만 보이고 4초 뒤 사라진다. 놓치면 안 되는 내용은 Banner로 보인다 */
export function ToastProvider({ children }: { children: ReactNode }) {
  const [toast, setToast] = useState<Toast>();

  const showToast = useCallback((message: string, tone: ToastTone = "default") => {
    setToast((previous) => ({ id: (previous?.id ?? 0) + 1, message, tone }));
  }, []);

  useEffect(() => {
    if (!toast) {
      return;
    }
    const timer = setTimeout(() => setToast(undefined), VISIBLE_MILLISECONDS);
    return () => clearTimeout(timer);
  }, [toast]);

  const Icon = toast && ICONS[toast.tone];

  return (
    <ToastContext value={showToast}>
      {children}
      {/* 읽어 주는 도구가 알아차리게 빈 상자를 늘 둔다 */}
      <div role="status" className="pointer-events-none fixed inset-x-0 bottom-xl z-50 flex justify-center px-md">
        {toast && Icon && (
          <p
            key={toast.id}
            className="flex w-full max-w-[358px] items-center gap-sm rounded-md bg-bg-inverse px-md py-sm text-body-medium text-text-inverse shadow-overlay"
          >
            <Icon aria-hidden className="size-icon-md shrink-0 text-icon-inverse" />
            {toast.message}
          </p>
        )}
      </div>
    </ToastContext>
  );
}
