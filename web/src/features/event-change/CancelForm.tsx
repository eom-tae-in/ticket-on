"use client";

import { useState } from "react";
import { useSubmit } from "@/shared/lib/useSubmit";
import { Button } from "@/shared/ui/Button";
import { FormError } from "@/shared/ui/FormError";
import { TextField } from "@/shared/ui/TextField";
import { CauseFields, ORGANIZER_CAUSE } from "./CauseFields";
import type { CancellationImpact, Cause } from "./eventChangeApi";
import { RefundSummary } from "./RefundSummary";

type CancelFormProps = {
  impact: CancellationImpact;
  /** 확인하려고 그대로 적어야 하는 행사 이름 */
  eventTitle: string;
  submitLabel: string;
  onSubmit: (request: { cause: Cause; explanation: string | null; eventTitle: string }) => Promise<void>;
  onClose: () => void;
};

/** 되돌릴 수 없는 취소 — 사유와 돌려줄 돈을 보고 행사 이름을 적어야 누를 수 있다 */
export function CancelForm({ impact, eventTitle, submitLabel, onSubmit, onClose }: CancelFormProps) {
  const [cause, setCause] = useState<Cause>(ORGANIZER_CAUSE);
  const [explanation, setExplanation] = useState("");
  const [typed, setTyped] = useState("");
  const { submit, pending, fieldErrors, formError } = useSubmit(onSubmit);
  const explained = cause === ORGANIZER_CAUSE || explanation.trim() !== "";

  return (
    <form
      noValidate
      className="flex flex-col gap-md"
      onSubmit={(event) => {
        event.preventDefault();
        void submit({ cause, explanation: cause === ORGANIZER_CAUSE ? null : explanation.trim(), eventTitle: typed });
      }}
    >
      <CauseFields
        cause={cause}
        onCauseChange={setCause}
        explanation={explanation}
        onExplanationChange={setExplanation}
        error={fieldErrors.explanation}
      />
      <RefundSummary impact={impact} cause={cause} />
      <TextField
        size="medium"
        label="확인을 위해 행사 이름을 적어 주세요"
        helper={eventTitle}
        autoComplete="off"
        value={typed}
        onChange={(event) => setTyped(event.target.value)}
        error={fieldErrors.eventTitle}
      />
      <FormError error={formError} />
      <div className="flex gap-xs *:flex-1 md:justify-end md:*:flex-none">
        <Button variant="secondary" size="medium" onClick={onClose}>
          닫기
        </Button>
        <Button type="submit" variant="danger" size="medium" pending={pending} disabled={typed.trim() !== eventTitle || !explained}>
          {submitLabel}
        </Button>
      </div>
    </form>
  );
}
