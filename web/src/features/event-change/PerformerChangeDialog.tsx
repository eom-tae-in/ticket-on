"use client";

import { useQuery } from "@tanstack/react-query";
import { useRouter } from "next/navigation";
import { useId, useState } from "react";
import { eventPartKey } from "@/shared/event/organizerEventApi";
import { QueryView } from "@/shared/layout/QueryView";
import { formatNumber } from "@/shared/lib/money";
import { formatSession } from "@/shared/lib/sessionTime";
import { useSubmit } from "@/shared/lib/useSubmit";
import { bookingStatusPage } from "@/shared/navigation/organizerPages";
import { Button } from "@/shared/ui/Button";
import { Dialog } from "@/shared/ui/Dialog";
import { FormError } from "@/shared/ui/FormError";
import { TextField } from "@/shared/ui/TextField";
import { announcePerformerChange, getPerformerChange, type PerformerChange, type SessionPath } from "./eventChangeApi";
import { useFinishChange } from "./useFinishChange";

/** 출연자 변경 알림 — 보내면 그 회차 표는 공제 없이 취소할 수 있고 10%를 배상한다 */
export function PerformerChangeDialog({ path }: { path: SessionPath }) {
  const router = useRouter();
  const finish = useFinishChange(path);
  const formId = useId();
  const change = useQuery({
    queryKey: [...eventPartKey(path, "changes"), "performer-change", path.sessionId],
    queryFn: () => getPerformerChange(path),
    refetchOnMount: "always",
  });
  const [description, setDescription] = useState("");
  /** 출연 칸에 새로 적을 것. 고치기 전에는 지금 출연 칸이다 */
  const [performers, setPerformers] = useState<string>();
  const current = change.data?.performers;
  const { submit, pending, fieldErrors, formError } = useSubmit(async () => {
    await announcePerformerChange(path, { description: description.trim(), performers: current ? (performers ?? current).trim() : null });
    finish("출연자 변경을 알렸습니다");
  });
  const close = () => router.push(bookingStatusPage(path.organizerId, path.eventId));

  return (
    <Dialog
      open
      title="출연자 변경 알림"
      onClose={close}
      actions={
        <>
          <Button variant="secondary" size="medium" onClick={close}>
            취소
          </Button>
          <Button type="submit" form={formId} size="medium" pending={pending} disabled={!change.data || description.trim() === ""}>
            알림 보내기
          </Button>
        </>
      }
    >
      <QueryView query={change}>
        {(loaded) => (
          <form
            id={formId}
            noValidate
            className="flex flex-col gap-md"
            onSubmit={(event) => {
              event.preventDefault();
              void submit();
            }}
          >
            <TextField size="medium" label="회차" value={formatSession(loaded)} disabled readOnly />
            <TextField
              size="medium"
              label="바뀐 내용"
              helper="관객에게 이대로 갑니다"
              placeholder="주연 김배우 → 박배우 (건강 문제)"
              maxLength={100}
              autoComplete="off"
              value={description}
              onChange={(event) => setDescription(event.target.value)}
              error={fieldErrors.description}
            />
            {loaded.performers && (
              <TextField
                size="medium"
                label="이 회차의 출연"
                helper="행사 페이지에 보이는 출연 칸을 함께 바꿉니다"
                maxLength={100}
                autoComplete="off"
                value={performers ?? loaded.performers}
                onChange={(event) => setPerformers(event.target.value)}
                error={fieldErrors.performers}
              />
            )}
            <Consequences change={loaded} />
            <FormError error={formError} />
          </form>
        )}
      </QueryView>
    </Dialog>
  );
}

function Consequences({ change: { bookers, tickets, bundleTickets, invitations } }: { change: PerformerChange }) {
  return (
    <section aria-label="보내면 바로 일어나는 일" className="rounded-lg bg-bg-subtle p-md">
      <h3 className="pb-xs text-label-medium text-text-primary">보내면 바로 일어나는 일</h3>
      <ul className="flex list-disc flex-col gap-2xs ps-md text-body-small">
        <li>
          예매자 {formatNumber(bookers)}명({formatNumber(tickets)}장)에게 문자와 이메일이 갑니다.
        </li>
        <li>그 회차 표는 회차 시작 전까지 공제 없이 취소할 수 있고, 취소하면 10%를 배상합니다. 배상은 정산에서 뺍니다.</li>
        {bundleTickets > 0 && <li>묶음권 {formatNumber(bundleTickets)}장은 그날만 포기하고 돌려받을 수 있습니다.</li>}
        {invitations > 0 && <li>초대권 {formatNumber(invitations)}건에도 알립니다.</li>}
        <li>되돌릴 수 없습니다.</li>
      </ul>
    </section>
  );
}
