"use client";

import { useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { ApiError } from "@/shared/api/ApiError";
import { eventKey, type EventPath } from "@/shared/event/organizerEventApi";
import { CheckboxGroup } from "@/shared/ui/CheckboxGroup";
import { FormDialog } from "@/shared/ui/FormDialog";
import { useToast } from "@/shared/ui/Toast";
import { recallInvitation, type Invitation } from "./invitationApi";
import { liveTickets } from "./invitationText";

/** 초대권 회수 — 단체면 일부만 고를 수 있다 */
export function RecallDialog({ path, invitation, onClose }: { path: EventPath; invitation: Invitation; onClose: () => void }) {
  const queryClient = useQueryClient();
  const showToast = useToast();
  const tickets = liveTickets(invitation).filter(({ status }) => status !== "PERFORMANCE_ENDED");
  const [selected, setSelected] = useState<ReadonlySet<number>>(() => new Set(tickets.map(({ ticketId }) => ticketId)));

  return (
    <FormDialog
      title={`${invitation.recipient} 초대권을 회수할까요?`}
      submitLabel={tickets.length > 1 ? `${selected.size}장 회수` : "회수"}
      submitVariant="danger"
      onSubmit={async () => {
        if (selected.size === 0) {
          throw ApiError.ofField("tickets", "회수할 티켓을 골라 주세요.");
        }
        await recallInvitation({ ...path, invitationId: invitation.invitationId }, [...selected]);
        await queryClient.invalidateQueries({ queryKey: eventKey(path) });
        showToast(`초대권 ${selected.size}장을 회수했습니다`, "success");
      }}
      onClose={onClose}
    >
      {(fieldErrors) => (
        <>
          <p>회수한 티켓의 QR은 바로 쓸 수 없게 되고 되돌릴 수 없습니다. 자리는 다시 초대할 수 있습니다. 받는 분께는 따로 알리지 않습니다.</p>
          {tickets.length > 1 && (
            <CheckboxGroup
              label="회수할 티켓"
              options={tickets.map(({ ticketId, label }) => ({ id: ticketId, label }))}
              selected={selected}
              onChange={setSelected}
              error={selected.size === 0 ? fieldErrors.tickets : undefined}
            />
          )}
        </>
      )}
    </FormDialog>
  );
}
