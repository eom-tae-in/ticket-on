"use client";

import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { textOf } from "@/shared/lib/fieldValues";
import { FormDialog } from "@/shared/ui/FormDialog";
import { QuantityStepper } from "@/shared/ui/QuantityStepper";
import { RadioField } from "@/shared/ui/RadioField";
import { RadioGroup } from "@/shared/ui/RadioGroup";
import { TextField } from "@/shared/ui/TextField";
import { useToast } from "@/shared/ui/Toast";
import { enterWithoutTicket, getStaffNickname, STAFF_NICKNAME_KEY, type CheckinDesk, type TicketlessEntry } from "./checkinApi";

type Reason = TicketlessEntry["reason"];

const REASONS: readonly { value: Reason; label: string }[] = [
  { value: "PHONE_OFF", label: "폰이 꺼짐" },
  { value: "NOT_FOUND", label: "조회되지 않음" },
  { value: "OTHER", label: "기타 (직접 입력)" },
];

/** 서버의 한도와 같다. 넘으면 서버가 까닭을 알려 준다 */
const MAX_HEAD_COUNT = 99;

type TicketlessEntryDialogProps = {
  desk: CheckinDesk;
  /** 수동 검색으로 못 찾고 왔으면 조회되지 않음 */
  initialReason?: Reason;
  onClose: () => void;
};

/** 티켓 없이 입장 처리 — 운영진에게만 있다. 누가 들여보냈는지 남긴다 */
export function TicketlessEntryDialog({ desk, initialReason = "PHONE_OFF", onClose }: TicketlessEntryDialogProps) {
  const showToast = useToast();
  const nickname = useQuery({ queryKey: STAFF_NICKNAME_KEY, queryFn: getStaffNickname });
  const [headCount, setHeadCount] = useState(1);
  const [reason, setReason] = useState<Reason>(initialReason);
  const entrance = desk.entrances.find(({ entranceId }) => entranceId === desk.selectedEntranceId);

  async function save(values: FormData) {
    await enterWithoutTicket({ headCount, reason, reasonDetail: reason === "OTHER" ? textOf(values, "reasonDetail") : undefined });
    showToast(`티켓 없이 ${headCount}명을 입장 처리했습니다`, "success");
  }

  return (
    <FormDialog
      title="티켓 없이 입장 처리"
      submitLabel={`${headCount}명 입장 처리`}
      onSubmit={save}
      onClose={onClose}
      fieldOfCode={{ TICKETLESS_ENTRY_REASON_REQUIRED: "reasonDetail" }}
    >
      {(fieldErrors) => (
        <>
          <p>찾지 못한 관객을 현장 판단으로 들여보냅니다. 관객 이름은 남기지 않습니다.</p>
          <div className="flex flex-col items-start gap-2xs">
            <p className="text-label-medium text-text-primary">인원</p>
            <QuantityStepper label="인원" unit="명" min={1} max={MAX_HEAD_COUNT} value={headCount} onChange={setHeadCount} />
          </div>
          <RadioGroup label="사유" stacked>
            {REASONS.map(({ value, label }) => (
              <RadioField key={value} name="reason" value={value} label={label} checked={reason === value} onChange={() => setReason(value)} />
            ))}
          </RadioGroup>
          {reason === "OTHER" && (
            <TextField size="medium" label="직접 입력" name="reasonDetail" maxLength={50} autoFocus error={fieldErrors.reasonDetail} />
          )}
          <div className="flex flex-col gap-2xs">
            <p className="text-label-medium text-text-primary">입구</p>
            <p>{entrance?.name} (지금 선택된 입구)</p>
          </div>
          <p className="rounded-sm bg-bg-subtle p-sm text-caption">
            처리한 사람{nickname.data && `: ${nickname.data}`} · 시각 · 입구 · 인원 · 사유가 기록되고 30일 뒤 숫자만 남습니다.
          </p>
        </>
      )}
    </FormDialog>
  );
}
