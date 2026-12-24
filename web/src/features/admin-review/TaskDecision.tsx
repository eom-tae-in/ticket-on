"use client";

import { useState, type ReactNode } from "react";
import { useSubmit } from "@/shared/lib/useSubmit";
import { Button } from "@/shared/ui/Button";
import { CheckboxField } from "@/shared/ui/CheckboxField";
import { FormError } from "@/shared/ui/FormError";
import { TextArea } from "@/shared/ui/TextArea";

type TaskDecisionProps = {
  /** 처리하기 전에 관리자가 확인할 것. 표시해야 누를 수 있다 */
  confirmation: string;
  approveLabel: string;
  onApprove: () => Promise<void>;
  approveDisabled?: boolean;
  /** 거절할 수 있는 건이면 준다. helper는 사유를 누가 보는지 */
  rejection?: { label: string; helper: string; onReject: (reason: string) => Promise<void> };
  /** 거절 대신 왼쪽에 두는 버튼 */
  secondary?: ReactNode;
};

/** 확인할 것에 표시하고 처리하거나, 사유를 적어 돌려보낸다 */
export function TaskDecision({ confirmation, approveLabel, onApprove, approveDisabled = false, rejection, secondary }: TaskDecisionProps) {
  const [confirmed, setConfirmed] = useState(false);
  /** 거절 사유. 거절을 누르기 전에는 없다 */
  const [reason, setReason] = useState<string>();
  const approve = useSubmit(onApprove);
  const reject = useSubmit(async (written: string) => rejection?.onReject(written));

  if (rejection && reason !== undefined) {
    return (
      <>
        <TextArea
          label={`${rejection.label} 사유`}
          helper={rejection.helper}
          autoFocus
          value={reason}
          onChange={(event) => setReason(event.target.value)}
          error={reject.fieldErrors.reason}
        />
        <FormError error={reject.formError} />
        <div className="flex justify-end gap-xs">
          <Button variant="secondary" size="medium" disabled={reject.pending} onClick={() => setReason(undefined)}>
            돌아가기
          </Button>
          <Button size="medium" pending={reject.pending} disabled={reason.trim() === ""} onClick={() => reject.submit(reason.trim())}>
            {rejection.label}하기
          </Button>
        </div>
      </>
    );
  }
  return (
    <>
      <CheckboxField label={confirmation} checked={confirmed} onChange={(event) => setConfirmed(event.target.checked)} />
      <FormError error={approve.formError} />
      <div className="flex justify-end gap-xs">
        {secondary}
        {rejection && (
          <Button variant="secondary" size="medium" disabled={approve.pending} onClick={() => setReason("")}>
            {rejection.label}
          </Button>
        )}
        <Button size="medium" pending={approve.pending} disabled={!confirmed || approveDisabled} onClick={() => approve.submit()}>
          {approveLabel}
        </Button>
      </div>
    </>
  );
}
