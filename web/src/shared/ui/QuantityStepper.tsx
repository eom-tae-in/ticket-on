import { Minus, Plus } from "lucide-react";
import type { ReactNode } from "react";

type QuantityStepperProps = {
  /** 무엇의 매수인지 — 화면을 읽어 주는 도구가 버튼 이름에 붙여 읽는다 */
  label: string;
  /** 하나를 세는 말 — 장, 명 */
  unit?: string;
  value: number;
  min?: number;
  max: number;
  onChange: (value: number) => void;
};

/** Figma Quantity Stepper */
export function QuantityStepper({ label, unit = "장", value, min = 0, max, onChange }: QuantityStepperProps) {
  return (
    <div role="group" aria-label={label} className="inline-flex h-control-md items-center rounded-sm border border-border-strong bg-bg-surface">
      <StepButton label={`한 ${unit} 빼기`} disabled={value <= min} onClick={() => onChange(value - 1)}>
        <Minus aria-hidden className="size-icon-md" />
      </StepButton>
      <output className="w-[52px] text-center text-label-large text-text-primary">{value}</output>
      <StepButton label={`한 ${unit} 더하기`} disabled={value >= max} onClick={() => onChange(value + 1)}>
        <Plus aria-hidden className="size-icon-md" />
      </StepButton>
    </div>
  );
}

function StepButton({ label, disabled, onClick, children }: { label: string; disabled: boolean; onClick: () => void; children: ReactNode }) {
  return (
    <button
      type="button"
      aria-label={label}
      disabled={disabled}
      onClick={onClick}
      className="flex size-control-md items-center justify-center rounded-sm text-icon-primary enabled:hover:bg-bg-subtle disabled:cursor-not-allowed disabled:text-icon-disabled"
    >
      {children}
    </button>
  );
}
