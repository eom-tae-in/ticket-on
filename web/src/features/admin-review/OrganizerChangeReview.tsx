"use client";

import { useQuery } from "@tanstack/react-query";
import { Card } from "@/shared/layout/Card";
import { FactBox } from "@/shared/layout/FactBox";
import { QueryView } from "@/shared/layout/QueryView";
import { SummaryRow } from "@/shared/ui/SummaryRow";
import {
  approveOrganizerChange,
  getOrganizerChangeReview,
  organizerChangeKey,
  rejectOrganizerChange,
  type OrganizerChangeReview as Review,
} from "./adminReviewApi";
import { TaskDecision } from "./TaskDecision";
import { formatMoment, Outcome, TaskFrame } from "./TaskFrame";
import { useFinishTask } from "./useFinishTask";

const KINDS: Record<Review["kind"], { name: string; approveLabel: string }> = {
  SETTLEMENT_ACCOUNT: { name: "정산 계좌 변경 확인", approveLabel: "새 계좌로 바꾸기" },
  BUSINESS_INFORMATION: { name: "사업자 정보 변경 확인", approveLabel: "새 정보로 바꾸기" },
};

/** 정산 계좌 · 사업자 정보 변경 확인 — 심사 때 받은 번호로 본인인지 확인한 뒤 바꾼다 */
export function OrganizerChangeReview({ requestId }: { requestId: number }) {
  const review = useQuery({ queryKey: organizerChangeKey(requestId), queryFn: () => getOrganizerChangeReview(requestId) });
  return <QueryView query={review}>{(data) => <ReviewView review={data} />}</QueryView>;
}

function ReviewView({ review }: { review: Review }) {
  const { changeRequestId, kind, status, organizerName, requester, requesterIsOwner, requestedAt } = review;
  const finish = useFinishTask(organizerChangeKey(changeRequestId));
  const { name, approveLabel } = KINDS[kind];

  return (
    <TaskFrame name={name} description={`${organizerName} · ${requesterIsOwner ? "소유자" : "신청한 사람"} ${requester.nickname}`}>
      {status !== "UNDER_REVIEW" && (
        <Outcome
          done={status === "APPROVED"}
          title={status === "APPROVED" ? "새 정보로 바꾼 신청입니다" : "반려한 신청입니다"}
          at={review.reviewedAt}
          reason={review.rejectionReason}
        />
      )}
      <Card>
        <FactBox>
          {kind === "SETTLEMENT_ACCOUNT" ? <AccountRows review={review} /> : <BusinessRows review={review} />}
          <SummaryRow label="신청한 때">{formatMoment(requestedAt)}</SummaryRow>
          {!requesterIsOwner && <SummaryRow label="지금 소유자">{review.currentOwner?.nickname ?? "없음"}</SummaryRow>}
        </FactBox>
        {status === "UNDER_REVIEW" && (
          <TaskDecision
            confirmation="심사 때 받은 번호로 통화해 본인을 확인했습니다"
            approveLabel={approveLabel}
            onApprove={async () => {
              await approveOrganizerChange(changeRequestId);
              await finish(`${organizerName}의 ${kind === "SETTLEMENT_ACCOUNT" ? "정산 계좌를" : "사업자 정보를"} 바꿨습니다`);
            }}
            rejection={{
              label: "반려",
              helper: "주최자에게 그대로 보냅니다",
              onReject: async (reason) => {
                await rejectOrganizerChange(changeRequestId, reason);
                await finish("변경 신청을 반려했습니다");
              },
            }}
          />
        )}
      </Card>
    </TaskFrame>
  );
}

function AccountRows({ review: { currentSettlementAccount, requestedSettlementAccount } }: { review: Review }) {
  return (
    <>
      <SummaryRow label="지금 계좌" wrap>
        {accountText(currentSettlementAccount)}
      </SummaryRow>
      <SummaryRow label="새 계좌" wrap>
        {accountText(requestedSettlementAccount)}
      </SummaryRow>
    </>
  );
}

function accountText(account: Review["currentSettlementAccount"]): string {
  return account ? `${account.bankName} ${account.accountNumber} · ${account.accountHolder}` : "없음";
}

const BUSINESS_FIELDS = [
  ["상호", "tradeName"],
  ["대표자 성명", "representativeName"],
  ["사업장 주소", "businessAddress"],
  ["사업장 전화번호", "businessPhoneNumber"],
  ["사업자등록번호", "businessRegistrationNumber"],
] as const;

/** 바뀌는 칸은 앞뒤를 함께 보인다. 한쪽이 없으면 비사업자다 */
function BusinessRows({ review: { currentBusinessInformation: current, requestedBusinessInformation: requested } }: { review: Review }) {
  return (
    <>
      {current && !requested && <SummaryRow label="새 정보">비사업자</SummaryRow>}
      {!current && requested && <SummaryRow label="지금">비사업자</SummaryRow>}
      {BUSINESS_FIELDS.map(([label, field]) => {
        const [before, after] = [current?.[field], requested?.[field]];
        return (
          <SummaryRow key={field} label={label} wrap>
            {before && after && before !== after ? `${before} → ${after}` : (after ?? before)}
          </SummaryRow>
        );
      })}
    </>
  );
}
