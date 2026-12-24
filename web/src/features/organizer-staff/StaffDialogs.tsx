"use client";

import { useQueryClient } from "@tanstack/react-query";
import { textOf } from "@/shared/lib/fieldValues";
import { ORGANIZER_HOME_KEY } from "@/shared/organizer/organizerHomeApi";
import { leaveTo } from "@/shared/navigation/leaveTo";
import { FormDialog } from "@/shared/ui/FormDialog";
import { Select } from "@/shared/ui/Select";
import { TextField } from "@/shared/ui/TextField";
import { useToast } from "@/shared/ui/Toast";
import {
  cancelInvitation,
  inviteOperator,
  leaveOrganizer,
  removeOperator,
  staffKey,
  transferOwnership,
  type StaffInvitation,
  type StaffMember,
} from "./staffApi";

type DialogProps = { organizerId: number; onClose: () => void };

export function InviteDialog({ organizerId, onClose }: DialogProps) {
  const refresh = useStaffRefresh(organizerId);

  async function invite(values: FormData) {
    const email = textOf(values, "email").trim();
    await inviteOperator(organizerId, email);
    await refresh(`${email}에 초대를 보냈습니다`);
  }

  return (
    <FormDialog
      title="운영자 초대"
      submitLabel="초대 보내기"
      onSubmit={invite}
      onClose={onClose}
      fieldOfCode={{ ALREADY_ORGANIZER_STAFF: "email", STAFF_INVITATION_ALREADY_PENDING: "email" }}
    >
      {(fieldErrors) => (
        <>
          <p>받은 사람이 이 이메일의 주최자 로그인으로 수락하면 바로 운영자가 됩니다. 로그인이 없으면 만들고 수락하면 됩니다.</p>
          <TextField
            size="medium"
            label="이메일"
            name="email"
            type="email"
            autoComplete="off"
            helper="7일 안에 수락해야 합니다"
            error={fieldErrors.email}
          />
        </>
      )}
    </FormDialog>
  );
}

export function CancelInvitationDialog({ organizerId, invitation, onClose }: DialogProps & { invitation: StaffInvitation }) {
  const refresh = useStaffRefresh(organizerId);

  async function cancel() {
    // 그사이 받은 사람이 먼저 답했으면 목록이 바뀌어 있다
    await cancelInvitation(organizerId, invitation.invitationId);
    await refresh("초대를 취소했습니다");
  }

  return (
    <FormDialog title="초대를 취소할까요?" submitLabel="초대 취소" cancelLabel="닫기" submitVariant="danger" onSubmit={cancel} onClose={onClose}>
      {() => <p>{invitation.inviteeEmail}에 보낸 초대로 더는 들어올 수 없습니다. 같은 이메일로 다시 초대할 수 있습니다.</p>}
    </FormDialog>
  );
}

export function RemovalDialog({ organizerId, operator, onClose }: DialogProps & { operator: StaffMember }) {
  const refresh = useStaffRefresh(organizerId);

  async function remove() {
    await removeOperator(organizerId, operator.staffAccountId);
    await refresh(`${operator.nickname}님을 내보냈습니다`);
  }

  return (
    <FormDialog
      title={`${operator.nickname}님을 내보낼까요?`}
      submitLabel="내보내기"
      submitVariant="danger"
      onSubmit={remove}
      onClose={onClose}
    >
      {() => <p>이 주최자의 행사를 더는 볼 수 없고, 본인에게 메일로 알립니다. 함께한 이력은 남습니다.</p>}
    </FormDialog>
  );
}

export function TransferDialog({ organizerId, operators, onClose }: DialogProps & { operators: readonly StaffMember[] }) {
  const refresh = useStaffRefresh(organizerId);

  async function transfer(values: FormData) {
    const receiver = operators.find((operator) => String(operator.staffAccountId) === textOf(values, "receiver")) ?? operators[0];
    await transferOwnership(organizerId, receiver.staffAccountId);
    await refresh(`${receiver.nickname}님이 소유자가 되었습니다`);
  }

  return (
    <FormDialog title="소유자를 넘길까요?" submitLabel="소유자 넘기기" submitVariant="danger" onSubmit={transfer} onClose={onClose}>
      {() => (
        <>
          <p>
            넘기면 바로 바뀌고 나는 운영자로 남습니다. 정산 계좌 · 행사 취소 · 운영진 관리는 새 소유자만 할 수 있습니다. 되돌리려면 새
            소유자가 다시 넘겨야 합니다.
          </p>
          <Select
            size="medium"
            label="새 소유자"
            name="receiver"
            options={operators.map(({ staffAccountId, nickname, email }) => ({
              value: String(staffAccountId),
              label: email ? `${nickname} (${email})` : nickname,
            }))}
          />
        </>
      )}
    </FormDialog>
  );
}

export function LeavingDialog({ organizerId, organizerName, onClose }: DialogProps & { organizerName: string }) {
  async function leave() {
    await leaveOrganizer(organizerId);
    // 소속이 바뀌어 앞 화면의 값이 모두 옛것이 된다
    await leaveTo("/organizer");
  }

  return (
    <FormDialog title={`${organizerName}에서 나갈까요?`} submitLabel="나가기" submitVariant="danger" onSubmit={leave} onClose={onClose}>
      {() => <p>이 주최자의 행사를 더는 볼 수 없습니다. 다시 들어오려면 소유자가 초대해야 합니다. 함께한 이력은 남습니다.</p>}
    </FormDialog>
  );
}

/** 운영진과 내 역할이 바뀌었다 — 목록과 메뉴를 새로 고치고 결과를 알린다 */
function useStaffRefresh(organizerId: number) {
  const queryClient = useQueryClient();
  const showToast = useToast();

  return async (message: string) => {
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: staffKey(organizerId) }),
      queryClient.invalidateQueries({ queryKey: ORGANIZER_HOME_KEY }),
    ]);
    showToast(message, "success");
  };
}
