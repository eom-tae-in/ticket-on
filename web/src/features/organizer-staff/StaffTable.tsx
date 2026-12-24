"use client";

import { EllipsisVertical } from "lucide-react";
import { useState } from "react";
import { formatMonthDay } from "@/shared/lib/koreanTime";
import { STAFF_ROLE_NAMES } from "@/shared/organizer/staffRole";
import { Badge } from "@/shared/ui/Badge";
import { IconButton } from "@/shared/ui/IconButton";
import { Menu } from "@/shared/ui/Menu";
import { Table, TableCell, TableRow, type Column } from "@/shared/ui/Table";
import { CancelInvitationDialog, RemovalDialog } from "./StaffDialogs";
import type { StaffInvitation, StaffList, StaffMember } from "./staffApi";

const COLUMNS: readonly Column[] = [
  { label: "닉네임", width: "min-w-[200px]" },
  { label: "역할", width: "w-[120px]" },
  { label: "지금 역할을 맡은 때", width: "w-[180px]" },
];
const MENU_COLUMN: Column = { label: "메뉴", hidden: true, width: "w-[60px]" };

type StaffTableProps = {
  organizerId: number;
  staff: StaffList;
  myAccountId?: number;
  /** 이메일 · 답을 기다리는 초대 · 줄 메뉴는 소유자에게만 보인다 */
  isOwner: boolean;
};

export function StaffTable({ organizerId, staff, myAccountId, isOwner }: StaffTableProps) {
  const [removing, setRemoving] = useState<StaffMember>();
  const [cancelling, setCancelling] = useState<StaffInvitation>();

  return (
    <>
      <Table label="운영진 목록" columns={isOwner ? [...COLUMNS, MENU_COLUMN] : COLUMNS}>
        {staff.members.map((member) => (
          <TableRow key={member.staffAccountId}>
            <TableCell primary caption={member.email}>
              {member.nickname}
              {member.staffAccountId === myAccountId && " (나)"}
            </TableCell>
            <TableCell>
              <Badge tone={member.role === "OWNER" ? "brand" : "neutral"}>{STAFF_ROLE_NAMES[member.role]}</Badge>
            </TableCell>
            <TableCell>{sinceMonth(member.since)}</TableCell>
            {isOwner && (
              <TableCell align="end">
                {member.role === "OPERATOR" && (
                  <RowMenu name={member.nickname} item={{ label: "내보내기", onSelect: () => setRemoving(member) }} />
                )}
              </TableCell>
            )}
          </TableRow>
        ))}
        {staff.invitations.map((invitation) => (
          <TableRow key={`invitation ${invitation.invitationId}`}>
            <TableCell
              primary
              caption={`${formatMonthDay(invitation.invitedAt)} 초대 보냄 · ${formatMonthDay(invitation.expiresAt)}까지 수락 대기`}
            >
              {invitation.inviteeEmail}
            </TableCell>
            <TableCell>
              <Badge tone="info">초대 중</Badge>
            </TableCell>
            <TableCell>—</TableCell>
            <TableCell align="end">
              <RowMenu name={invitation.inviteeEmail} item={{ label: "초대 취소", onSelect: () => setCancelling(invitation) }} />
            </TableCell>
          </TableRow>
        ))}
      </Table>
      {removing && <RemovalDialog organizerId={organizerId} operator={removing} onClose={() => setRemoving(undefined)} />}
      {cancelling && (
        <CancelInvitationDialog organizerId={organizerId} invitation={cancelling} onClose={() => setCancelling(undefined)} />
      )}
    </>
  );
}

function RowMenu({ name, item }: { name: string; item: { label: string; onSelect: () => void } }) {
  return (
    <Menu
      label={`${name} 메뉴`}
      align="end"
      items={[item]}
      trigger={(button) => (
        <IconButton
          {...button}
          size="small"
          label={`${name} 메뉴 열기`}
          icon={<EllipsisVertical aria-hidden className="size-icon-md" />}
        />
      )}
    />
  );
}

/** 2019. 3 ~ */
function sinceMonth(since: string): string {
  const [year, month] = since.split("-");
  return `${year}. ${Number(month)} ~`;
}
