"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { useAdminAccount } from "@/shared/admin/useAdminAccount";
import { Card } from "@/shared/layout/Card";
import { QueryView } from "@/shared/layout/QueryView";
import { formatMonthDayWeekday, formatTime } from "@/shared/lib/koreanTime";
import { formatNumber } from "@/shared/lib/money";
import { useSubmit } from "@/shared/lib/useSubmit";
import { Button } from "@/shared/ui/Button";
import { ConfirmedButton } from "@/shared/ui/ConfirmedButton";
import { FormError } from "@/shared/ui/FormError";
import { PageHeader } from "@/shared/ui/PageHeader";
import { Table, TableCell, TableRow } from "@/shared/ui/Table";
import { TextArea } from "@/shared/ui/TextArea";
import { TextField } from "@/shared/ui/TextField";
import { useToast } from "@/shared/ui/Toast";
import { getMarketingOverview, MARKETING_KEY, sendMarketingMail, sendTestMarketingMail, type MarketingOverview } from "./operationsApi";

const COLUMNS = [
  { label: "제목" },
  { label: "보낸 때", width: "w-[180px]" },
  { label: "받는 사람", align: "end", width: "w-[130px]" },
  { label: "상태", width: "w-[160px]" },
] as const;

/** 마케팅 발송 — 수신에 동의한 관객에게 새 소식을 이메일로 보낸다 (docs/12 "마케팅 발송") */
export function MarketingScreen() {
  const overview = useQuery({ queryKey: MARKETING_KEY, queryFn: getMarketingOverview, refetchOnMount: "always" });
  return (
    <QueryView query={overview}>
      {(data) => (
        <>
          <PageHeader title="마케팅 발송" description={`수신에 동의한 ${formatNumber(data.recipients)}명에게 이메일로 보냅니다`} />
          <div className="flex flex-col gap-xl">
            <MailForm overview={data} />
            {data.recent.length > 0 && <RecentMails recent={data.recent} />}
          </div>
        </>
      )}
    </QueryView>
  );
}

function MailForm({ overview: { recipients, sender } }: { overview: MarketingOverview }) {
  const queryClient = useQueryClient();
  const showToast = useToast();
  const myEmail = useAdminAccount().data?.email;
  const [title, setTitle] = useState("");
  const [body, setBody] = useState("");
  const written = title.trim() !== "" && body.trim() !== "";
  const mail = { title: title.trim(), body: body.trim() };
  const test = useSubmit(async () => {
    await sendTestMarketingMail(mail);
    showToast(`${myEmail ?? "내 이메일"}로 보냈습니다`, "success");
  });
  const all = useSubmit(async () => {
    const sentTo = await sendMarketingMail(mail);
    setTitle("");
    setBody("");
    await queryClient.invalidateQueries({ queryKey: MARKETING_KEY });
    showToast(`${formatNumber(sentTo)}명에게 보내기 시작했습니다`, "success");
  });
  const fieldErrors = { ...test.fieldErrors, ...all.fieldErrors };

  return (
    <div className="max-w-[640px]">
      <Card>
        <TextField
          size="medium"
          label="제목"
          helper="앞에 (광고)가 저절로 붙습니다"
          placeholder="3월에 새로 열린 공연 6편"
          autoComplete="off"
          value={title}
          onChange={(event) => setTitle(event.target.value)}
          error={fieldErrors.title}
        />
        <TextArea label="본문" value={body} onChange={(event) => setBody(event.target.value)} error={fieldErrors.body} />
        <p className="text-caption text-text-secondary">본문 아래에 저절로 붙습니다: {sender} · 수신 거부</p>
        <FormError error={test.formError ?? all.formError} />
        <div className="flex flex-wrap justify-end gap-xs">
          <Button variant="secondary" size="medium" pending={test.pending} disabled={!written || all.pending} onClick={() => test.submit()}>
            나에게 먼저 보내기
          </Button>
          <ConfirmedButton
            label={recipients === 0 ? "동의한 사람이 없습니다" : `${formatNumber(recipients)}명에게 보내기`}
            title={`${formatNumber(recipients)}명에게 보낼까요?`}
            pending={all.pending}
            disabled={!written || recipients === 0 || test.pending}
            onConfirm={() => all.submit()}
          >
            제목은 &lsquo;(광고) {mail.title}&rsquo;입니다. 보낸 뒤에는 멈추거나 고칠 수 없습니다.
          </ConfirmedButton>
        </div>
      </Card>
    </div>
  );
}

function RecentMails({ recent }: Pick<MarketingOverview, "recent">) {
  return (
    <section className="flex flex-col gap-md">
      <h2 className="text-heading-small text-text-primary">지난 발송</h2>
      <Table label="지난 발송" columns={COLUMNS}>
        {recent.map(({ marketingMailId, title, requestedAt, recipients, waiting }) => (
          <TableRow key={marketingMailId}>
            <TableCell primary>{title}</TableCell>
            <TableCell>
              {formatMonthDayWeekday(requestedAt)} {formatTime(requestedAt)}
            </TableCell>
            <TableCell align="end">{formatNumber(recipients)}명</TableCell>
            <TableCell>{waiting > 0 ? `보내는 중 · ${formatNumber(waiting)}명 남음` : "보냄"}</TableCell>
          </TableRow>
        ))}
      </Table>
    </section>
  );
}
