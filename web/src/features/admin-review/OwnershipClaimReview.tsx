"use client";

import { useQuery } from "@tanstack/react-query";
import { Card } from "@/shared/layout/Card";
import { FactBox } from "@/shared/layout/FactBox";
import { QueryView } from "@/shared/layout/QueryView";
import { Banner } from "@/shared/ui/Banner";
import { SummaryRow } from "@/shared/ui/SummaryRow";
import {
  approveOwnershipClaim,
  getOwnershipClaimReview,
  ownershipClaimKey,
  rejectOwnershipClaim,
  type OwnershipClaimReview as Review,
} from "./adminReviewApi";
import { ExternalLinks } from "./ExternalLinks";
import { TaskDecision } from "./TaskDecision";
import { formatMoment, Outcome, TaskFrame } from "./TaskFrame";
import { useFinishTask } from "./useFinishTask";

/** 소유자 이전 — 소유자와 연락이 끊겼다는 운영자의 신청을 확인한다 */
export function OwnershipClaimReview({ claimId }: { claimId: number }) {
  const review = useQuery({ queryKey: ownershipClaimKey(claimId), queryFn: () => getOwnershipClaimReview(claimId) });
  return <QueryView query={review}>{(data) => <ReviewView review={data} />}</QueryView>;
}

function ReviewView({ review }: { review: Review }) {
  const { ownershipClaimId, organizerName, status, claimant, ownerAtSubmission, currentOwner, applicationContact: contact } = review;
  const finish = useFinishTask(ownershipClaimKey(ownershipClaimId));
  const ownerChanged = currentOwner?.staffAccountId !== ownerAtSubmission.staffAccountId;
  const blocked = !review.claimantIsOperator || ownerChanged;

  return (
    <TaskFrame name="소유자 이전" description={`${organizerName} · 운영자 ${claimant.nickname} 신청 · ${formatMoment(review.submittedAt)}`}>
      {status !== "UNDER_REVIEW" && (
        <Outcome
          done={status === "APPROVED"}
          title={status === "APPROVED" ? "소유자를 바꾼 신청입니다" : "반려한 신청입니다"}
          at={review.reviewedAt}
          reason={review.rejectionReason}
        />
      )}
      {status === "UNDER_REVIEW" && blocked && (
        <Banner tone="warning" title={ownerChanged ? "신청한 뒤에 소유자가 바뀌었습니다" : "신청한 사람이 지금은 운영자가 아닙니다"}>
          소유자를 바꿀 수 없습니다. 신청을 반려해 주세요.
        </Banner>
      )}
      <Card>
        <FactBox>
          <SummaryRow label="지금 소유자">{currentOwner?.nickname ?? "없음"}</SummaryRow>
          <SummaryRow label="새 소유자">{claimant.nickname}</SummaryRow>
          {contact && (
            <>
              <SummaryRow label="심사 때 받은 연락처" wrap>
                {contact.contactPhoneNumber}
              </SummaryRow>
              <SummaryRow label="심사 때 받은 이메일" wrap>
                {contact.email}
              </SummaryRow>
              <SummaryRow label="홈페이지·SNS" wrap>
                <ExternalLinks links={contact.websiteAndSnsLinks} />
              </SummaryRow>
            </>
          )}
        </FactBox>
        <p className="text-body-medium whitespace-pre-wrap text-text-primary">{review.reason}</p>
        {status === "UNDER_REVIEW" && (
          <TaskDecision
            confirmation="심사 때 받은 연락처와 SNS로 소유자에게 연락했습니다"
            approveLabel="소유자 바꾸기"
            approveDisabled={blocked}
            onApprove={async () => {
              await approveOwnershipClaim(ownershipClaimId);
              await finish(`${organizerName}의 소유자를 ${claimant.nickname} 님으로 바꿨습니다`);
            }}
            rejection={{
              label: "반려",
              helper: "신청한 운영자에게 그대로 보냅니다",
              onReject: async (reason) => {
                await rejectOwnershipClaim(ownershipClaimId, reason);
                await finish("소유자 이전 신청을 반려했습니다");
              },
            }}
          />
        )}
      </Card>
    </TaskFrame>
  );
}
