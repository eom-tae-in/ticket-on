"use client";

import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { QueryView } from "@/shared/layout/QueryView";
import { getMyProfile, MY_PROFILE_KEY } from "@/shared/organizer/myProfileApi";
import { getOrganizerHome, ORGANIZER_HOME_KEY } from "@/shared/organizer/organizerHomeApi";
import { useIsOwner } from "@/shared/organizer/useIsOwner";
import { Button } from "@/shared/ui/Button";
import { PageHeader } from "@/shared/ui/PageHeader";
import { InviteDialog } from "./StaffDialogs";
import { LeavingCard, OwnershipClaimCard, TransferCard } from "./StaffCards";
import { getStaff, staffKey, type StaffList } from "./staffApi";
import { StaffTable } from "./StaffTable";

/** 운영진 — 목록은 운영진 누구나 보고, 초대 · 내보내기 · 넘기기는 소유자만 한다(docs/13 "운영진 관리") */
export function StaffScreen({ organizerId }: { organizerId: number }) {
  const staff = useQuery({ queryKey: staffKey(organizerId), queryFn: () => getStaff(organizerId) });
  const home = useQuery({ queryKey: ORGANIZER_HOME_KEY, queryFn: getOrganizerHome });
  const me = useQuery({ queryKey: MY_PROFILE_KEY, queryFn: getMyProfile });
  const isOwner = useIsOwner(organizerId);
  const [inviting, setInviting] = useState(false);
  const organizerName = home.data?.affiliations.find((affiliation) => affiliation.organizerId === organizerId)?.organizerName;

  return (
    <>
      <PageHeader
        title="운영진"
        description={staff.data && [organizerName, ...countsOf(staff.data)].filter(Boolean).join(" · ")}
        actions={
          isOwner && (
            <Button size="medium" onClick={() => setInviting(true)}>
              운영자 초대
            </Button>
          )
        }
      />
      <QueryView query={staff}>
        {(data) => (
          <div className="flex max-w-[960px] flex-col gap-xl">
            <StaffTable organizerId={organizerId} staff={data} myAccountId={me.data?.staffAccountId} isOwner={isOwner} />
            {isOwner ? (
              <TransferCard organizerId={organizerId} operators={data.members.filter((member) => member.role === "OPERATOR")} />
            ) : (
              <>
                <OwnershipClaimCard organizerId={organizerId} />
                <LeavingCard organizerId={organizerId} organizerName={organizerName ?? "이 주최자"} />
              </>
            )}
            <p className="text-caption text-text-secondary">
              운영자는 이 주최자의 모든 행사를 다룹니다. 행사 취소 · 회차 취소 · 출연자 변경 · 지연 처리 · 정산 계좌 · 운영진 관리는
              소유자만 할 수 있습니다.
            </p>
          </div>
        )}
      </QueryView>
      {inviting && <InviteDialog organizerId={organizerId} onClose={() => setInviting(false)} />}
    </>
  );
}

function countsOf({ members, invitations }: StaffList): string[] {
  const operators = members.filter((member) => member.role === "OPERATOR").length;
  return [`소유자 ${members.length - operators}명`, `운영자 ${operators}명`, ...(invitations.length > 0 ? [`초대 대기 ${invitations.length}건`] : [])];
}
