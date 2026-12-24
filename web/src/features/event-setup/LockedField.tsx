import { Lock } from "lucide-react";
import { classNames } from "@/shared/lib/classNames";
import { CONTROL_SIZES, controlClassName, FieldFrame } from "@/shared/ui/FieldFrame";

/** 지금은 고칠 수 없는 칸 — 숨기지 않고 자물쇠와 까닭을 보인다(docs/04 "예매가 열린 뒤 수정 범위") */
export function LockedField({ label, value, reason }: { label: string; value: string; reason?: string }) {
  return (
    <FieldFrame label={label} helper={reason} disabled>
      {(control) => (
        <span className="relative">
          <input {...control} value={value} readOnly disabled className={classNames(controlClassName(false), CONTROL_SIZES.medium, "truncate pe-4xl")} />
          <Lock aria-hidden className="pointer-events-none absolute end-md top-1/2 size-icon-md -translate-y-1/2 text-icon-disabled" />
        </span>
      )}
    </FieldFrame>
  );
}
