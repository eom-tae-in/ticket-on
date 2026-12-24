"use client";

import { useQueryClient } from "@tanstack/react-query";
import { useRouter } from "next/navigation";
import { eventsPage } from "@/shared/navigation/organizerPages";
import { FormDialog } from "@/shared/ui/FormDialog";
import { useToast } from "@/shared/ui/Toast";
import { deleteEvent, eventListKey, type EventPath } from "./eventSetupApi";

/** 행사 지우기 확인 — 지우면 내 행사로 간다 */
export function DeleteEventDialog({ path, title, onClose }: { path: EventPath; title: string; onClose: () => void }) {
  const router = useRouter();
  const queryClient = useQueryClient();
  const showToast = useToast();

  async function remove() {
    await deleteEvent(path);
    await queryClient.invalidateQueries({ queryKey: eventListKey(path.organizerId) });
    showToast("행사를 삭제했습니다", "success");
    router.push(eventsPage(path.organizerId));
  }

  return (
    <FormDialog title="행사를 삭제할까요?" submitLabel="삭제하기" submitVariant="danger" onSubmit={remove} onClose={onClose}>
      {() => <p>‘{title}’을(를) 지웁니다. 되돌릴 수 없고, 이미 알려 준 행사 링크는 “삭제된 행사입니다”로 보입니다.</p>}
    </FormDialog>
  );
}
