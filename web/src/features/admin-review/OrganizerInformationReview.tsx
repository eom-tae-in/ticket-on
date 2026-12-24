"use client";

import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { Card } from "@/shared/layout/Card";
import { FactBox } from "@/shared/layout/FactBox";
import { QueryView } from "@/shared/layout/QueryView";
import { TwoColumns } from "@/shared/layout/TwoColumns";
import { Breadcrumb } from "@/shared/layout/Breadcrumb";
import { PageHeader } from "@/shared/ui/PageHeader";
import { RadioField } from "@/shared/ui/RadioField";
import { RadioGroup } from "@/shared/ui/RadioGroup";
import { SummaryRow } from "@/shared/ui/SummaryRow";
import {
  getOrganizerInformationReview,
  organizerInformationKey,
  provideOrganizerInformation,
  rejectOrganizerInformation,
  type OrganizerInformationReview as Review,
} from "./adminReviewApi";
import { TaskDecision } from "./TaskDecision";
import { formatMoment, Outcome } from "./TaskFrame";
import { useFinishTask } from "./useFinishTask";
import { WORK_QUEUE } from "./workKinds";

type Ground = NonNullable<Review["ground"]>;

const GROUNDS: Record<Ground, { label: string; description: string; confirmation: string }> = {
  OFFICIAL_REQUEST: {
    label: "분쟁조정기구·법원의 요청",
    description: "요청 공문을 받은 경우",
    confirmation: "공문과 예매 내역이 맞는지 확인했습니다",
  },
  ORGANIZER_CONSENT: {
    label: "주최자 동의",
    description: "주최자가 이메일로 동의한 경우",
    confirmation: "동의한 이메일과 예매 내역이 맞는지 확인했습니다",
  },
};

/** 비사업자 주최자 정보 제공 — 분쟁이 났을 때 근거를 확인하고 관객에게 보낸다 */
export function OrganizerInformationReview({ requestId }: { requestId: number }) {
  const review = useQuery({ queryKey: organizerInformationKey(requestId), queryFn: () => getOrganizerInformationReview(requestId) });
  return (
    <QueryView query={review}>
      {(data) => (
        <>
          <PageHeader
            breadcrumb={<Breadcrumb parent={WORK_QUEUE} current="주최자 정보 제공" />}
            title={data.organizerName}
            description={`주최자 정보 제공 요청 · ${formatMoment(data.registeredAt)} · 비사업자`}
          />
          <TwoColumns
            main={<Request review={data} />}
            side={data.status === "WAITING" ? <Decision review={data} /> : <Closed review={data} />}
          />
        </>
      )}
    </QueryView>
  );
}

function Request({ review }: { review: Review }) {
  return (
    <div className="flex flex-col gap-xl">
      <Card title="요청 내용">
        <dl className="flex flex-col gap-sm">
          <SummaryRow label="요청한 곳" wrap>
            {review.requester}
          </SummaryRow>
          <SummaryRow label="사건번호" wrap>
            {review.caseNumber ?? "없음"}
          </SummaryRow>
          <SummaryRow label="행사" wrap>
            {review.eventTitle}
          </SummaryRow>
          <SummaryRow label="받을 관객" wrap>
            {review.audienceEmail ?? "탈퇴한 관객"} · 예매 {review.bookingNumber}
          </SummaryRow>
        </dl>
      </Card>
      <Card title="제공할 정보">
        <FactBox>
          <SummaryRow label={review.organizerType === "GROUP" ? "단체명" : "이름"} wrap>
            {review.contactName}
          </SummaryRow>
          <SummaryRow label="담당자 연락처">{review.contactPhoneNumber}</SummaryRow>
        </FactBox>
      </Card>
    </div>
  );
}

function Decision({ review: { requestId, organizerName } }: { review: Review }) {
  const finish = useFinishTask(organizerInformationKey(requestId));
  const [ground, setGround] = useState<Ground>("OFFICIAL_REQUEST");

  return (
    <Card title="제공 근거">
      <RadioGroup label="근거" stacked>
        {(Object.keys(GROUNDS) as Ground[]).map((key) => (
          <RadioField
            key={key}
            name="ground"
            label={GROUNDS[key].label}
            description={GROUNDS[key].description}
            checked={ground === key}
            onChange={() => setGround(key)}
          />
        ))}
      </RadioGroup>
      <p className="text-body-small text-text-secondary">관객에게 이메일로 보내고, 제공한 날과 근거를 기록합니다.</p>
      <TaskDecision
        // 근거를 바꾸면 확인할 것도 달라진다
        key={ground}
        confirmation={GROUNDS[ground].confirmation}
        approveLabel="정보 제공"
        onApprove={async () => {
          await provideOrganizerInformation(requestId, ground);
          await finish(`${organizerName}의 정보를 관객에게 보냈습니다`);
        }}
        rejection={{
          label: "거절",
          helper: "기록에만 남고 관객에게 보내지 않습니다",
          onReject: async (reason) => {
            await rejectOrganizerInformation(requestId, reason);
            await finish("정보 제공 요청을 거절했습니다");
          },
        }}
      />
    </Card>
  );
}

function Closed({ review: { status, ground, closedAt, rejectionReason } }: { review: Review }) {
  const provided = status === "PROVIDED";
  return (
    <Outcome
      done={provided}
      title={provided ? "관객에게 정보를 보낸 요청입니다" : "거절한 요청입니다"}
      at={closedAt}
      reason={ground ? GROUNDS[ground].label : rejectionReason}
    />
  );
}
