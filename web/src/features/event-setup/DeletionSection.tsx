"use client";

import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { useIsOwner } from "@/shared/organizer/useIsOwner";
import { Button } from "@/shared/ui/Button";
import { DeleteEventDialog } from "./DeleteEventDialog";
import { eventListKey, getEventList, type EventPath } from "./eventSetupApi";
import { StepSection } from "./SetupFrame";

/** 행사 삭제 — 판매를 시작한 뒤에는 소유자만, 팔린 표와 초대권이 없었을 때만 한다. 지금 팔린 것이 있으면 버튼을 두지 않는다 */
export function DeletionSection({ path, title }: { path: EventPath; title: string }) {
  const isOwner = useIsOwner(path.organizerId);
  const events = useQuery({ queryKey: eventListKey(path.organizerId), queryFn: () => getEventList(path.organizerId) });
  const [deleting, setDeleting] = useState(false);
  const listed = [...(events.data?.inProgress ?? []), ...(events.data?.past ?? [])].find(({ eventId }) => eventId === path.eventId);

  if (!isOwner || !listed || listed.soldCount > 0 || listed.invitedCount > 0) {
    return null;
  }
  return (
    <StepSection title="행사 삭제" description="표가 팔리거나 초대권을 발권한 적이 한 번도 없을 때만 지울 수 있습니다.">
      <div>
        <Button variant="danger" size="medium" onClick={() => setDeleting(true)}>
          행사 삭제
        </Button>
      </div>
      {deleting && <DeleteEventDialog path={path} title={title} onClose={() => setDeleting(false)} />}
    </StepSection>
  );
}
