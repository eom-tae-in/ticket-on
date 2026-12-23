"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { Card } from "@/shared/layout/Card";
import { QueryView } from "@/shared/layout/QueryView";
import { formatFullDate, formatMonthDayWeekday, formatTime } from "@/shared/lib/koreanTime";
import { useSubmit } from "@/shared/lib/useSubmit";
import { Banner } from "@/shared/ui/Banner";
import { Button } from "@/shared/ui/Button";
import { CheckboxField } from "@/shared/ui/CheckboxField";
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
  WORK_QUEUE_KEY,
  type ApplicationReview as Review,
} from "./adminReviewApi";
import { WORK_QUEUE_PAGE } from "./workKinds";

/** 주최자 신청 심사 — "실제로 있고 연락이 닿는 주최자인가"만 본다(docs/01 "주최자 신청과 승인") */
export function ApplicationReview({ applicationId }: { applicationId: number }) {
  const review = useQuery({ queryKey: applicationReviewKey(applicationId), queryFn: () => getApplicationReview(applicationId) });

  return <QueryView query={review}>{(data) => <ReviewView review={data} />}</QueryView>;
}

function ReviewView({ review }: { review: Review }) {
  return (
    <>
      <PageHeader
        breadcrumb={
          <nav aria-label="위치">
            <Link href={WORK_QUEUE_PAGE} className="hover:underline">
              처리 목록
            </Link>
            {" / 주최자 신청"}
          </nav>
        }
        title={review.form.name}
        description={`주최자 신청 · ${formatMonthDayWeekday(review.submittedAt)} ${formatTime(review.submittedAt)} · 심사 기한 ${formatMonthDayWeekday(review.reviewDueDate)}`}
      />
      <div className="flex flex-col items-start gap-xl lg:flex-row">
        <div className="w-full min-w-0 lg:flex-1">
          <ApplicationContent review={review} />
        </div>
        <div className="w-full shrink-0 lg:w-[320px] xl:w-[400px]">
          {review.status === "UNDER_REVIEW" ? <Decision review={review} /> : <Decided review={review} />}
        </div>
      </div>
    </>
  );
}

function ApplicationContent({ review }: { review: Review }) {
  const { form } = review;
  const { settlementAccount: account, businessInformation: business } = form;

  return (
    <Card title="신청 내용">
      <dl className="flex flex-col gap-sm">
        <SummaryRow label="구분">{form.organizerType === "GROUP" ? "단체" : "개인"}</SummaryRow>
        <SummaryRow label="신청한 사람">
          {review.applicantNickname} (주최자 로그인 · {formatFullDate(review.applicantSignedUpAt)} 가입)
        </SummaryRow>
        <SummaryRow label="담당자 연락처">{form.contactPhoneNumber}</SummaryRow>
        <SummaryRow label="이메일">{form.email}</SummaryRow>
        <SummaryRow label="홈페이지·SNS">
          {form.websiteAndSnsLinks.length === 0
            ? "없음"
            : form.websiteAndSnsLinks.map((link) => (
                <a
                  key={link}
                  href={link}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="block text-end break-all text-text-brand hover:underline"
                >
                  {link}
                </a>
              ))}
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
        <h3 className="text-label-medium text-text-secondary">지난 행사 또는 계획</h3>
        <p className="text-body-medium whitespace-pre-wrap text-text-primary">{form.eventHistoryOrPlan}</p>
      </div>
      <SimilarClosedOrganizers organizers={review.similarClosedOrganizers} />
    </Card>
  );
}

/** 닫고 같은 이름으로 새로 신청해 취소 이력을 지우는 것을 막는다(docs/01 "닫힌 주최자를 다시 열 때") */
function SimilarClosedOrganizers({ organizers }: { organizers: Review["similarClosedOrganizers"] }) {
  if (organizers.length === 0) {
    return (
      <Banner tone="neutral" title="같은 소유자·단체명의 닫힌 주최자: 없음">
        소유자와 단체명이 같은 닫힌 주최자를 찾지 못했습니다.
      </Banner>
    );
  }
  return (
    <Banner tone="warning" title={`같은 소유자·단체명의 닫힌 주최자: ${organizers.length}곳`}>
      <ul>
        {organizers.map(({ organizerId, organizerName, sameOwner, sameName }) => (
          <li key={organizerId}>
            {organizerName} ({[sameOwner && "같은 소유자", sameName && "같은 단체명"].filter(Boolean).join(" · ")})
          </li>
        ))}
      </ul>
      <p>같은 단체로 보이면 새로 승인하지 말고 다시 열기로 돌려 주세요.</p>
    </Banner>
  );
}

const OWN_REASON = "직접 입력";

function Decision({ review }: { review: Review }) {
  const { applicationId, checklist, rejectionReasonTemplates } = review;
  const router = useRouter();
  const queryClient = useQueryClient();
  const showToast = useToast();
  const [checked, setChecked] = useState<readonly string[]>([]);
  const [template, setTemplate] = useState("");
  const [ownReason, setOwnReason] = useState("");
  const reason = template === OWN_REASON ? ownReason.trim() : template;

  async function finish(message: string) {
    await queryClient.invalidateQueries({ queryKey: WORK_QUEUE_KEY });
    queryClient.removeQueries({ queryKey: applicationReviewKey(applicationId) });
    showToast(message, "success");
    router.push(WORK_QUEUE_PAGE);
  }
  const approve = useSubmit(async () => {
    await approveApplication(applicationId);
    await finish(`${review.form.name}을(를) 승인했습니다`);
  });
  const reject = useSubmit(async () => {
    await rejectApplication(applicationId, reason);
    await finish(`${review.form.name}을(를) 반려했습니다`);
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
          승인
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
