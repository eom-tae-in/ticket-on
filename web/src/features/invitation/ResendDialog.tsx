"use client";

import { useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { eventPartKey, type EventPath } from "@/shared/event/organizerEventApi";
import { formatDigits, PHONE_NUMBER_FORMAT } from "@/shared/lib/digits";
import { textOf } from "@/shared/lib/fieldValues";
import { FormDialog } from "@/shared/ui/FormDialog";
import { RadioField } from "@/shared/ui/RadioField";
import { RadioGroup } from "@/shared/ui/RadioGroup";
import { TextField } from "@/shared/ui/TextField";
import { useToast } from "@/shared/ui/Toast";
import { resendInvitation, type Invitation } from "./invitationApi";
import { DELIVERY_NAMES } from "./invitationText";

const WAYS = ["SMS", "EMAIL"] as const;

/** 같은 링크를 문자나 이메일로 다시 보낸다 */
export function ResendDialog({ path, invitation, onClose }: { path: EventPath; invitation: Invitation; onClose: () => void }) {
  const queryClient = useQueryClient();
  const showToast = useToast();
  const [delivery, setDelivery] = useState<(typeof WAYS)[number]>(!invitation.phoneNumber && invitation.email ? "EMAIL" : "SMS");
  const bySms = delivery === "SMS";

  return (
    <FormDialog
      title={`${invitation.recipient} 초대권 다시 보내기`}
      submitLabel="보내기"
      fieldOfCode={{ CONTACT_REQUIRED_FOR_DELIVERY: bySms ? "phoneNumber" : "email" }}
      onSubmit={async (values) => {
        await resendInvitation(
          { ...path, invitationId: invitation.invitationId },
          { delivery, ...(bySms ? { phoneNumber: textOf(values, "phoneNumber").trim() || null } : { email: textOf(values, "email").trim() || null }) },
        );
        await queryClient.invalidateQueries({ queryKey: eventPartKey(path, "invitations") });
        showToast(`${DELIVERY_NAMES[delivery]}로 링크를 보냈습니다`, "success");
      }}
      onClose={onClose}
    >
      {(fieldErrors) => (
        <>
          <p>처음과 같은 링크를 보냅니다. 새로 적은 연락처는 이 초대권에 남습니다.</p>
          <RadioGroup label="보낼 방법">
            {WAYS.map((way) => (
              <RadioField key={way} name="delivery" label={DELIVERY_NAMES[way]} checked={delivery === way} onChange={() => setDelivery(way)} />
            ))}
          </RadioGroup>
          {bySms ? (
            <TextField
              key="phoneNumber"
              size="medium"
              type="tel"
              name="phoneNumber"
              label="휴대폰 번호"
              placeholder="010-0000-0000"
              defaultValue={formatDigits(invitation.phoneNumber ?? "", PHONE_NUMBER_FORMAT)}
              error={fieldErrors.phoneNumber}
            />
          ) : (
            <TextField
              key="email"
              size="medium"
              type="email"
              name="email"
              label="이메일"
              placeholder="press@example.com"
              defaultValue={invitation.email ?? ""}
              error={fieldErrors.email}
            />
          )}
        </>
      )}
    </FormDialog>
  );
}
