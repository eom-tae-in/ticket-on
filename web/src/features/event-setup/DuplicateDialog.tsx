"use client";

import { useQueryClient } from "@tanstack/react-query";
import { useRouter } from "next/navigation";
import { textOf } from "@/shared/lib/fieldValues";
import { Select } from "@/shared/ui/Select";
import { useToast } from "@/shared/ui/Toast";
import { duplicateEvent, eventListKey, type EventListData } from "./eventSetupApi";
import { FormDialog } from "@/shared/ui/FormDialog";
import { setupPage } from "./setupSteps";

type DuplicateDialogProps = {
  organizerId: string;
  events: EventListData;
  /** 줄 메뉴에서 열었으면 그 행사를 먼저 골라 둔다 */
  selectedEventId?: number;
  onClose: () => void;
};

/** 행사 복제 — 고른 행사로 새 작성 중 행사를 만들고 첫 단계를 연다 */
export function DuplicateDialog({ organizerId, events, selectedEventId, onClose }: DuplicateDialogProps) {
  const router = useRouter();
  const queryClient = useQueryClient();
  const showToast = useToast();
  const candidates = [...events.inProgress, ...events.past, ...events.drafts];

  async function duplicate(values: FormData) {
    const copy = await duplicateEvent({ organizerId: Number(organizerId), eventId: Number(textOf(values, "eventId")) });
    await queryClient.invalidateQueries({ queryKey: eventListKey(organizerId) });
    showToast("복제했습니다. 회차부터 새로 넣어 주세요", "success");
    router.push(setupPage(organizerId, copy.eventId, "BASIC_INFORMATION"));
  }

  return (
    <FormDialog title="행사 복제" submitLabel="복제하기" onSubmit={duplicate} onClose={onClose}>
      {() => (
        <>
          <Select
            size="medium"
            label="복제할 행사"
            name="eventId"
            defaultValue={selectedEventId ?? candidates[0]?.eventId}
            options={candidates.map(({ eventId, title }) => ({ value: String(eventId), label: title }))}
          />
          <p>
            좌석 배치도와 구역, 가격, 입구, 판매 설정, 소개 글을 가져옵니다. 날짜와 회차, 예매 오픈 시각, 공개 수준, 조기예매, 쿠폰, 묶음권,
            초대권은 가져오지 않습니다.
          </p>
        </>
      )}
    </FormDialog>
  );
}
