"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import { QrCode } from "lucide-react";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { QueryView } from "@/shared/layout/QueryView";
import { useSubmit } from "@/shared/lib/useSubmit";
import { MY_TICKETS_HREF } from "@/shared/navigation/bookingPages";
import { sessionsText } from "@/shared/ticket/ticketSessions";
import { Banner } from "@/shared/ui/Banner";
import { Button } from "@/shared/ui/Button";
import { CheckboxField } from "@/shared/ui/CheckboxField";
import { EmptyState } from "@/shared/ui/EmptyState";
import { FormError } from "@/shared/ui/FormError";
import { RadioField } from "@/shared/ui/RadioField";
import { RadioGroup } from "@/shared/ui/RadioGroup";
import { TextArea } from "@/shared/ui/TextArea";
import { useToast } from "@/shared/ui/Toast";
import { TopAppBar } from "@/shared/ui/TopAppBar";
import { getQrReissueForm, requestQrReissue, type QrReissueForm, type QrReissueRequest } from "./ticketApi";

type Reason = QrReissueRequest["reason"];

const REASONS: { reason: Reason; label: string }[] = [
  { reason: "LEAKED", label: "티켓이 외부에 유출됨" },
  { reason: "ACCOUNT_STOLEN", label: "계정이 도용된 것 같음" },
  { reason: "OTHER", label: "기타 (직접 입력)" },
];

/** QR 재발행 신청 — 관리자가 확인한 뒤 새 QR로 바꾼다 (docs/07 "QR 재발행") */
export function QrReissueScreen({ bookingId }: { bookingId: number }) {
  const query = useQuery({ queryKey: ["qr-reissue", bookingId], queryFn: () => getQrReissueForm(bookingId) });
  return (
    <main className="mx-auto flex min-h-dvh w-full max-w-[480px] flex-col bg-bg-surface">
      <TopAppBar title="QR 재발행 신청" backHref={MY_TICKETS_HREF} />
      <QueryView query={query}>
        {(form) =>
          form.tickets.length > 0 ? (
            <ReissueContent form={form} />
          ) : (
            <EmptyState icon={QrCode} title="재발행할 수 있는 티켓이 없습니다" />
          )
        }
      </QueryView>
    </main>
  );
}

function ReissueContent({ form: { bookingId, eventTitle, tickets } }: { form: QrReissueForm }) {
  const router = useRouter();
  const client = useQueryClient();
  const showToast = useToast();
  const requestable = tickets.filter((ticket) => !ticket.requested);
  const [chosen, setChosen] = useState<readonly number[]>(tickets.length === 1 ? requestable.map((ticket) => ticket.ticketId) : []);
  const [reason, setReason] = useState<Reason>();
  const [reasonText, setReasonText] = useState("");
  const ready = chosen.length > 0 && reason !== undefined && (reason !== "OTHER" || reasonText.trim() !== "");

  const { submit, pending, fieldErrors, formError } = useSubmit(async () => {
    await requestQrReissue(bookingId, {
      ticketIds: [...chosen],
      reason: reason!,
      reasonText: reason === "OTHER" ? reasonText.trim() : undefined,
    });
    client.removeQueries({ queryKey: ["qr-reissue", bookingId] });
    showToast("QR 재발행을 신청했습니다. 처리되면 알려 드립니다.", "success");
    router.replace(MY_TICKETS_HREF);
  });

  return (
    <form
      className="flex flex-1 flex-col"
      onSubmit={(submitted) => {
        submitted.preventDefault();
        submit();
      }}
    >
      <div className="flex flex-1 flex-col gap-xl px-lg pt-md pb-xl">
        {tickets.length === 1 ? (
          <div className="flex flex-col gap-2xs rounded-lg bg-bg-subtle p-md">
            <h2 className="text-heading-small text-text-primary">{tickets[0].label}</h2>
            <p className="text-body-small text-text-secondary">
              {eventTitle} · {sessionsText(tickets[0].sessions)}
            </p>
            {tickets[0].requested && <p className="text-body-small text-text-secondary">이미 신청했습니다. 관리자가 확인하고 있습니다.</p>}
          </div>
        ) : (
          <fieldset>
            <legend className="text-label-medium text-text-primary">다시 받을 티켓</legend>
            <p className="text-body-small text-text-secondary">{eventTitle}</p>
            {tickets.map(({ ticketId, label, sessions, requested }) => (
              <CheckboxField
                key={ticketId}
                label={label}
                description={requested ? "이미 신청했습니다. 관리자가 확인하고 있습니다." : sessionsText(sessions)}
                disabled={requested}
                checked={chosen.includes(ticketId)}
                onChange={(event) => setChosen(event.target.checked ? [...chosen, ticketId] : chosen.filter((id) => id !== ticketId))}
              />
            ))}
          </fieldset>
        )}
        <div className="flex flex-col gap-xs">
          <RadioGroup label="사유" stacked>
            {REASONS.map((each) => (
              <RadioField
                key={each.reason}
                name="reason"
                label={each.label}
                checked={reason === each.reason}
                onChange={() => setReason(each.reason)}
              />
            ))}
          </RadioGroup>
          {reason === "OTHER" && (
            <TextArea label="무슨 일이 있었나요?" value={reasonText} onChange={(event) => setReasonText(event.target.value)} error={fieldErrors.reasonText} />
          )}
        </div>
        <Banner tone="warning" title="기존 QR과 공유 링크가 모두 무효가 됩니다">
          일행에게 공유한 티켓이 있다면 재발행 뒤 다시 보내 주세요.
        </Banner>
        <p className="text-caption text-text-secondary">
          관리자가 확인한 뒤 처리합니다. 저녁·주말에는 바로 처리되지 않을 수 있어요. 그사이 다른 사람이 먼저 들어갔다면 현장에서 이름과 연락처로 확인해
          들여보내 드립니다.
        </p>
      </div>
      <div className="sticky bottom-0 flex flex-col gap-xs border-t border-border-subtle bg-bg-surface px-lg pt-sm pb-xl">
        <FormError error={formError} />
        <Button type="submit" fullWidth disabled={!ready} pending={pending}>
          재발행 신청
        </Button>
      </div>
    </form>
  );
}
