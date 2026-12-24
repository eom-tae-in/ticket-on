"use client";

import { CircleAlert } from "lucide-react";
import type { ReactNode } from "react";
import { CheckboxField } from "@/shared/ui/CheckboxField";

type CheckboxGroupProps = {
  label: string;
  helper?: string;
  error?: string;
  options: readonly { id: number; label: string }[];
  selected: ReadonlySet<number>;
  onChange: (selected: ReadonlySet<number>) => void;
  /** 이름표 오른쪽에 두는 버튼 */
  action?: ReactNode;
};

/** 여러 개를 고르는 한 질문 — 구역, 날짜, 회차. 많으면 안에서 스크롤한다 */
export function CheckboxGroup({ label, helper, error, options, selected, onChange, action }: CheckboxGroupProps) {
  function toggle(id: number) {
    const next = new Set(selected);
    if (!next.delete(id)) {
      next.add(id);
    }
    onChange(next);
  }

  return (
    <fieldset className="flex w-full min-w-0 flex-col gap-2xs">
      <legend className="float-start w-full">
        <span className="text-label-medium text-text-primary">{label}</span>
      </legend>
      {action}
      <div className="grid max-h-[220px] gap-x-md overflow-y-auto sm:grid-cols-2">
        {options.map(({ id, label: optionLabel }) => (
          <CheckboxField key={id} label={optionLabel} checked={selected.has(id)} onChange={() => toggle(id)} />
        ))}
      </div>
      {error ? (
        <p role="alert" className="flex items-start gap-2xs text-caption text-text-danger">
          <CircleAlert aria-hidden className="size-icon-sm shrink-0 text-icon-danger" />
          {error}
        </p>
      ) : (
        helper && <p className="text-caption text-text-secondary">{helper}</p>
      )}
    </fieldset>
  );
}
