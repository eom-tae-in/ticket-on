"use client";

import { useQueryClient } from "@tanstack/react-query";
import { useState, type ReactNode } from "react";
import { Card } from "@/shared/layout/Card";
import { formatDigits } from "@/shared/lib/digits";
import { formatMonthDay } from "@/shared/lib/koreanTime";
import { Badge } from "@/shared/ui/Badge";
import { Banner } from "@/shared/ui/Banner";
import { Button } from "@/shared/ui/Button";
import { FormDialog } from "@/shared/ui/FormDialog";
import { SummaryRow } from "@/shared/ui/SummaryRow";
import { useToast } from "@/shared/ui/Toast";
import { BusinessFields, businessInformationOf, SettlementAccountFields, settlementAccountOf } from "./detailsFields";
import {
  businessDetailsKey,
  requestAccountChange,
  requestBusinessChange,
  type BusinessDetails,
  type BusinessInformation,
  type MaskedAccount,
} from "./settingsApi";

const REGISTRATION_NUMBER_FORMAT = { groups: [3, 2, 5], separator: "-" };

/** 사업자 정보 — 비사업자는 바꿀 것이 없다. 사업자 여부를 바꾸는 기능은 없다 */
export function BusinessCard({ details }: { details: BusinessDetails }) {
  const { organizerId, businessInformation, pendingBusinessInformationChange: change } = details;
  const request = useChangeRequest(organizerId);

  if (!businessInformation) {
    return (
      <Card title="사업자 정보">
        <p className="text-body-medium text-text-secondary">
          비사업자로 신청한 주최자입니다. 행사 페이지에는 안내 문구만 보이고, 분쟁이 생기면 관리자가 연락처를 제공합니다.
        </p>
      </Card>
    );
  }
  return (
    <Card title="사업자 정보" action={<ChangeAction pending={!!change} onClick={request.open} />}>
      <BusinessRows information={businessInformation} />
      {change && (
        <RequestedChange label="요청한 사업자 정보" requestedAt={change.requestedAt}>
          <BusinessRows information={change.requested} />
        </RequestedChange>
      )}
      {change ? (
        <Banner title="관리자가 확인한 뒤 적용됩니다">확인 중에는 지금 정보가 행사 페이지에 나갑니다.</Banner>
      ) : (
        <p className="text-caption text-text-secondary">{'행사 페이지 "판매자 정보"에 그대로 공개됩니다.'}</p>
      )}
      {request.opened && (
        <FormDialog
          title="사업자 정보 변경 요청"
          submitLabel="요청하기"
          onSubmit={(values) => request.send(requestBusinessChange(organizerId, businessInformationOf(values)))}
          onClose={request.close}
        >
          {(fieldErrors) => (
            <>
              <p>관리자가 확인한 뒤 적용하고 메일로 알려 드립니다.</p>
              <BusinessFields fieldErrors={fieldErrors} current={businessInformation} />
            </>
          )}
        </FormDialog>
      )}
    </Card>
  );
}

export function SettlementAccountCard({ details }: { details: BusinessDetails }) {
  const { organizerId, settlementAccount, pendingSettlementAccountChange: change } = details;
  const request = useChangeRequest(organizerId);

  return (
    <Card title="정산 계좌" action={<ChangeAction pending={!!change} onClick={request.open} />}>
      <dl>
        <SummaryRow label="지금 쓰는 계좌" wrap>
          {accountText(settlementAccount)}
        </SummaryRow>
        {change && (
          <SummaryRow label={`요청한 계좌 (${formatMonthDay(change.requestedAt)} 요청)`} wrap>
            {accountText(change.requested)}
          </SummaryRow>
        )}
      </dl>
      {change ? (
        <Banner title="관리자가 확인한 뒤 적용됩니다">
          확인 중에는 지금 계좌로 정산됩니다. 이미 정산이 끝난 건의 계좌는 바꿀 수 없습니다.
        </Banner>
      ) : (
        <p className="text-caption text-text-secondary">계좌를 바꾸면 관리자가 확인한 뒤 적용됩니다.</p>
      )}
      {request.opened && (
        <FormDialog
          title="정산 계좌 변경 요청"
          submitLabel="요청하기"
          onSubmit={(values) => request.send(requestAccountChange(organizerId, settlementAccountOf(values)))}
          onClose={request.close}
        >
          {(fieldErrors) => (
            <>
              <p>관리자가 확인한 뒤 적용하고 메일로 알려 드립니다. 그때까지 지금 계좌로 정산됩니다.</p>
              <SettlementAccountFields fieldErrors={fieldErrors} />
            </>
          )}
        </FormDialog>
      )}
    </Card>
  );
}

/** 변경 요청 창을 열고 닫고, 보낸 뒤 화면을 새로 고친다 */
function useChangeRequest(organizerId: number) {
  const queryClient = useQueryClient();
  const showToast = useToast();
  const [opened, setOpened] = useState(false);

  return {
    opened,
    open: () => setOpened(true),
    close: () => setOpened(false),
    send: async (request: Promise<void>) => {
      await request;
      await queryClient.invalidateQueries({ queryKey: businessDetailsKey(organizerId) });
      showToast("변경을 요청했습니다", "success");
    },
  };
}

/** 확인 중인 요청이 있으면 또 요청할 수 없다 */
function ChangeAction({ pending, onClick }: { pending: boolean; onClick: () => void }) {
  return pending ? (
    <Badge tone="warning">변경 확인 중</Badge>
  ) : (
    <Button variant="secondary" size="medium" onClick={onClick}>
      변경 요청
    </Button>
  );
}

function RequestedChange({ label, requestedAt, children }: { label: string; requestedAt: string; children: ReactNode }) {
  return (
    <div className="flex flex-col gap-xs border-t border-border-subtle pt-md">
      <h3 className="text-label-medium text-text-primary">
        {label} ({formatMonthDay(requestedAt)} 요청)
      </h3>
      {children}
    </div>
  );
}

function BusinessRows({ information }: { information: BusinessInformation }) {
  return (
    <dl>
      <SummaryRow label="상호" wrap>
        {information.tradeName}
      </SummaryRow>
      <SummaryRow label="대표자" wrap>
        {information.representativeName}
      </SummaryRow>
      <SummaryRow label="사업장 주소" wrap>
        {information.businessAddress}
      </SummaryRow>
      <SummaryRow label="사업장 전화번호" wrap>
        {information.businessPhoneNumber}
      </SummaryRow>
      <SummaryRow label="사업자등록번호" wrap>
        {formatDigits(information.businessRegistrationNumber, REGISTRATION_NUMBER_FORMAT)}
      </SummaryRow>
    </dl>
  );
}

function accountText({ bankName, maskedAccountNumber, accountHolder }: MaskedAccount): string {
  return `${bankName} ${maskedAccountNumber} · ${accountHolder}`;
}
