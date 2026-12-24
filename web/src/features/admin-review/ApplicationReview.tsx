"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import Link from "next/link";
import { useState } from "react";
import { Breadcrumb } from "@/shared/layout/Breadcrumb";
import { Card } from "@/shared/layout/Card";
import { QueryView } from "@/shared/layout/QueryView";
import { TwoColumns } from "@/shared/layout/TwoColumns";
import { formatFullDate, formatMonthDayWeekday, formatTime } from "@/shared/lib/koreanTime";
import { useAction } from "@/shared/lib/useAction";
import { withObjectParticle } from "@/shared/lib/particle";
import { useSubmit } from "@/shared/lib/useSubmit";
import { organizerDossierPage } from "@/shared/navigation/adminPages";
import { Banner } from "@/shared/ui/Banner";
import { Button } from "@/shared/ui/Button";
import { CheckboxField } from "@/shared/ui/CheckboxField";
import { Dialog } from "@/shared/ui/Dialog";
import { FormError } from "@/shared/ui/FormError";
import { PageHeader } from "@/shared/ui/PageHeader";
import { Select } from "@/shared/ui/Select";
import { SummaryRow } from "@/shared/ui/SummaryRow";
import { TextArea } from "@/shared/ui/TextArea";
import { useToast } from "@/shared/ui/Toast";
import {
  applicationReviewKey,
  approveApplication,
  getApplicationReview,
  rejectApplication,
  turnIntoReopening,
  WORK_QUEUE_KEY,
  type ApplicationReview as Review,
} from "./adminReviewApi";
import { ExternalLinks } from "./ExternalLinks";
import { useFinishTask } from "./useFinishTask";
import { WORK_QUEUE } from "./workKinds";

/** 주최자 신청 심사 — "실제로 있고 연락이 닿는 주최자인가"만 본다(docs/01 "주최자 신청과 승인") */
export function ApplicationReview({ applicationId }: { applicationId: number }) {
  const review = useQuery({ queryKey: applicationReviewKey(applicationId), queryFn: () => getApplicationReview(applicationId) });

  return <QueryView query={review}>{(data) => <ReviewView review={data} />}</QueryView>;
}

function ReviewView({ review }: { review: Review }) {
  const name = nameOf(review);
  return (
    <>
      <PageHeader
        breadcrumb={<Breadcrumb parent={WORK_QUEUE} current={name} />}
        title={review.form.name}
        description={`${name} · ${formatMonthDayWeekday(review.submittedAt)} ${formatTime(review.submittedAt)} · 심사 기한 ${formatMonthDayWeekday(review.reviewDueDate)}`}
      />
      <TwoColumns
        main={<ApplicationContent review={review} />}
        side={review.status === "UNDER_REVIEW" ? <Decision review={review} /> : <Decided review={review} />}
      />
    </>
  );
}

function nameOf({ kind }: Review): string {
  return kind === "REOPENING" ? "다시 열기 신청" : "주최자 신청";
}

function ApplicationContent({ review }: { review: Review }) {
  const { form } = review;
  const { settlementAccount: account, businessInformation: business } = form;

  return (
    <Card title="신청 내용">
      <dl className="flex flex-col gap-sm">
        <SummaryRow label="구분">{form.organizerType === "GROUP" ? "단체" : "개인"}</SummaryRow>
        <SummaryRow label="신청한 사람">
          {review.applicantNickname} (
          {review.reopeningHistory?.applicantWasLastOwner
            ? "닫을 때 소유자"
            : `주최자 로그인 · ${formatFullDate(review.applicantSignedUpAt)} 가입`}
          )
        </SummaryRow>
        <SummaryRow label="담당자 연락처">{form.contactPhoneNumber}</SummaryRow>
        <SummaryRow label="이메일">{form.email}</SummaryRow>
        <SummaryRow label="홈페이지·SNS" wrap>
          <ExternalLinks links={form.websiteAndSnsLinks} />
        </SummaryRow>
        <SummaryRow label="사업자 여부">{form.businessStatus === "BUSINESS" ? "사업자" : "비사업자"}</SummaryRow>
        {business && (
          <>
            <SummaryRow label="상호">{business.tradeName}</SummaryRow>
            <SummaryRow label="대표자 성명">{business.representativeName}</SummaryRow>
            <SummaryRow label="사업장 주소">{business.businessAddress}</SummaryRow>
            <SummaryRow label="사업장 전화번호">{business.businessPhoneNumber}</SummaryRow>
            <SummaryRow label="사업자등록번호">{business.businessRegistrationNumber}</SummaryRow>
          </>
        )}
        <SummaryRow label="정산 계좌">
          {account.bankName} {account.maskedAccountNumber} · {account.accountHolder}
        </SummaryRow>
      </dl>
      <div className="flex flex-col gap-2xs">
        <h3 className="text-label-medium text-text-secondary">{review.kind === "REOPENING" ? "다시 여는 계획" : "지난 행사 또는 계획"}</h3>
        <p className="text-body-medium whitespace-pre-wrap text-text-primary">{form.eventHistoryOrPlan}</p>
      </div>
      {review.reopeningHistory ? <History history={review.reopeningHistory} /> : <SimilarClosedOrganizers review={review} />}
    </Card>
  );
}

/** 다시 열어도 이어지는 이력(docs/01 "닫힌 주최자를 다시 열 때") */
function History({ history }: { history: NonNullable<Review["reopeningHistory"]> }) {
  const { closedAt, pastEventCount, lastEventDate, organizerCancellationCount, suspensionCount } = history;
  return (
    <div className="flex flex-col gap-2xs">
      <h3 className="text-label-medium text-text-secondary">이어지는 이력</h3>
      <dl className="flex flex-col gap-sm">
        <SummaryRow label="주최자명">{history.organizerName}</SummaryRow>
        {closedAt && <SummaryRow label="닫은 날">{formatFullDate(closedAt)}</SummaryRow>}
        <SummaryRow label="지난 행사">
          {pastEventCount === 0
            ? "없음"
            : [`${pastEventCount}개`, lastEventDate && `마지막 행사 ${formatFullDate(lastEventDate)}`].filter(Boolean).join(" · ")}
        </SummaryRow>
        <SummaryRow label="취소 이력">{timesOf(organizerCancellationCount)}</SummaryRow>
        <SummaryRow label="정지 이력">{timesOf(suspensionCount)}</SummaryRow>
      </dl>
    </div>
  );
}

function timesOf(count: number): string {
  return count === 0 ? "없음" : `${count}번`;
}

/** 닫고 같은 이름으로 새로 신청해 취소 이력을 지우는 것을 막는다(docs/01 "닫힌 주최자를 다시 열 때") */
function SimilarClosedOrganizers({ review: { applicationId, status, similarClosedOrganizers: organizers } }: { review: Review }) {
  const queryClient = useQueryClient();
  const showToast = useToast();
  const [chosen, setChosen] = useState<Review["similarClosedOrganizers"][number]>();
  const turn = useAction(async (closedOrganizerId: number) => {
    setChosen(undefined);
    await turnIntoReopening(applicationId, closedOrganizerId);
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: WORK_QUEUE_KEY }),
      queryClient.invalidateQueries({ queryKey: applicationReviewKey(applicationId) }),
    ]);
    showToast("다시 열기 신청으로 돌렸습니다", "success");
  });

  if (organizers.length === 0) {
    return (
      <Banner tone="neutral" title="같은 소유자·단체명의 닫힌 주최자: 없음">
        소유자와 단체명이 같은 닫힌 주최자를 찾지 못했습니다.
      </Banner>
    );
  }
  return (
    <Banner tone="warning" title={`같은 소유자·단체명의 닫힌 주최자: ${organizers.length}곳`}>
      <p>같은 단체로 보이면 새로 승인하지 말고 다시 열기로 돌려 주세요.</p>
      <ul>
        {organizers.map((organizer) => (
          <li key={organizer.organizerId} className="flex flex-wrap items-center justify-between gap-x-md">
            <span>
              <Link href={organizerDossierPage(organizer.organizerId)} className="text-label-medium text-text-primary hover:underline">
                {organizer.organizerName}
              </Link>{" "}
              ({[organizer.sameOwner && "같은 소유자", organizer.sameName && "같은 단체명"].filter(Boolean).join(" · ")})
            </span>
            {status === "UNDER_REVIEW" && (
              <Button variant="tertiary" size="medium" pending={turn.pending} onClick={() => setChosen(organizer)}>
                다시 열기로 돌리기
              </Button>
            )}
          </li>
        ))}
      </ul>
      <Dialog
        open={chosen !== undefined}
        title="다시 열기 신청으로 돌릴까요?"
        onClose={() => setChosen(undefined)}
        actions={
          <>
            <Button variant="secondary" size="medium" onClick={() => setChosen(undefined)}>
              닫기
            </Button>
            <Button size="medium" onClick={() => chosen && turn.run(chosen.organizerId)}>
              다시 열기로 돌리기
            </Button>
          </>
        }
      >
        이 신청은 새 주최자가 아니라 {withObjectParticle(chosen?.organizerName ?? "")} 다시 여는 신청이 됩니다. 행사 · 취소 · 정지 이력이
        이어집니다.
      </Dialog>
    </Banner>
  );
}

const OWN_REASON = "직접 입력";

function Decision({ review }: { review: Review }) {
  const { applicationId, checklist, rejectionReasonTemplates } = review;
  const finish = useFinishTask(applicationReviewKey(applicationId));
  const [checked, setChecked] = useState<readonly string[]>([]);
  const [template, setTemplate] = useState("");
  const [ownReason, setOwnReason] = useState("");
  const reopening = review.kind === "REOPENING";
  const reason = template === OWN_REASON ? ownReason.trim() : template;

  const approve = useSubmit(async () => {
    await approveApplication(applicationId);
    await finish(`${withObjectParticle(review.form.name)} ${reopening ? "다시 열었습니다" : "승인했습니다"}`);
  });
  const reject = useSubmit(async () => {
    await rejectApplication(applicationId, reason);
    await finish(`${withObjectParticle(review.form.name)} 반려했습니다`);
  });

  return (
    <Card title="심사">
      <p className="text-body-small text-text-secondary">실제로 있고 연락이 닿는 주최자인지 확인해 주세요.</p>
      <div>
        {checklist.map(({ item, label }) => (
          <CheckboxField
            key={item}
            label={label}
            checked={checked.includes(item)}
            onChange={(event) =>
              setChecked(event.target.checked ? [...checked, item] : checked.filter((checkedItem) => checkedItem !== item))
            }
          />
        ))}
      </div>
      <Select
        size="medium"
        label="반려 사유 (반려할 때)"
        placeholder="템플릿 고르기 또는 직접 입력"
        options={[...rejectionReasonTemplates, OWN_REASON].map((text) => ({ value: text, label: text }))}
        value={template}
        onChange={(event) => setTemplate(event.target.value)}
        error={template === OWN_REASON ? undefined : reject.fieldErrors.reason}
      />
      {template === OWN_REASON && (
        <TextArea
          label="사유"
          helper="신청한 분에게 이메일로 그대로 보냅니다"
          value={ownReason}
          onChange={(event) => setOwnReason(event.target.value)}
          error={reject.fieldErrors.reason}
        />
      )}
      <FormError error={approve.formError ?? reject.formError} />
      <div className="flex justify-end gap-xs">
        <Button
          variant="secondary"
          size="medium"
          pending={reject.pending}
          disabled={reason === "" || approve.pending}
          onClick={() => reject.submit()}
        >
          반려
        </Button>
        <Button
          size="medium"
          pending={approve.pending}
          disabled={checked.length < checklist.length || reject.pending}
          onClick={() => approve.submit()}
        >
          {reopening ? "다시 열기" : "승인"}
        </Button>
      </div>
    </Card>
  );
}

function Decided({ review }: { review: Review }) {
  const approved = review.status === "APPROVED";

  return (
    <Banner tone={approved ? "success" : "neutral"} title={approved ? "승인한 신청입니다" : "반려한 신청입니다"}>
      {review.reviewedAt && (
        <p>
          {formatMonthDayWeekday(review.reviewedAt)} {formatTime(review.reviewedAt)} 처리
        </p>
      )}
      {review.rejectionReason && <p>사유: {review.rejectionReason}</p>}
    </Banner>
  );
}
