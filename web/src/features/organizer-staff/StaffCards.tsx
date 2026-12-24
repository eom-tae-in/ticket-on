"use client";

import { useState, type ReactNode } from "react";
import { Card } from "@/shared/layout/Card";
import { ownershipClaimPage } from "@/shared/navigation/organizerPages";
import { Button, ButtonLink } from "@/shared/ui/Button";
import { LeavingDialog, TransferDialog } from "./StaffDialogs";
import type { StaffMember } from "./staffApi";

export function TransferCard({ organizerId, operators }: { organizerId: number; operators: readonly StaffMember[] }) {
  const [open, setOpen] = useState(false);
  const alone = operators.length === 0;

  return (
    <ActionCard
      title="소유자 넘기기"
      description={
        alone
          ? "이미 운영자인 사람에게만 넘길 수 있습니다. 먼저 운영자를 초대해 주세요."
          : "이미 운영자인 사람에게만 넘길 수 있습니다. 넘기면 운영자 전원과 관리자에게 알림이 가고, 나는 운영자로 남습니다."
      }
      action={
        <Button variant="secondary" size="medium" disabled={alone} onClick={() => setOpen(true)}>
          소유자 넘기기
        </Button>
      }
    >
      {open && <TransferDialog organizerId={organizerId} operators={operators} onClose={() => setOpen(false)} />}
    </ActionCard>
  );
}

export function OwnershipClaimCard({ organizerId }: { organizerId: number }) {
  return (
    <ActionCard
      title="소유자 이전 신청"
      description="소유자와 연락이 끊겨 넘겨받을 수 없을 때 관리자에게 신청합니다."
      action={
        <ButtonLink href={ownershipClaimPage(organizerId)} variant="secondary" size="medium">
          신청하기
        </ButtonLink>
      }
    />
  );
}

export function LeavingCard({ organizerId, organizerName }: { organizerId: number; organizerName: string }) {
  const [open, setOpen] = useState(false);

  return (
    <ActionCard
      title="이 주최자에서 나가기"
      description="더는 이 주최자의 행사를 다룰 수 없습니다. 함께한 이력은 남습니다."
      action={
        <Button variant="secondary" size="medium" onClick={() => setOpen(true)}>
          나가기
        </Button>
      }
    >
      {open && <LeavingDialog organizerId={organizerId} organizerName={organizerName} onClose={() => setOpen(false)} />}
    </ActionCard>
  );
}

/** 설명과 버튼 하나 */
function ActionCard({ title, description, action, children }: { title: string; description: string; action: ReactNode; children?: ReactNode }) {
  return (
    <Card>
      <div className="flex flex-wrap items-center justify-between gap-md">
        <div className="flex min-w-[200px] flex-1 flex-col gap-2xs">
          <h2 className="text-heading-small text-text-primary">{title}</h2>
          <p className="text-body-small text-text-secondary">{description}</p>
        </div>
        {action}
      </div>
      {children}
    </Card>
  );
}
