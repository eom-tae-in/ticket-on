"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import { CONTENT_TARGETS } from "@/shared/event/contentTargets";
import { eventPartKey, type EventPath } from "@/shared/event/organizerEventApi";
import { formatMonthDayWeekday } from "@/shared/lib/koreanTime";
import { withObjectParticle } from "@/shared/lib/particle";
import { useAction } from "@/shared/lib/useAction";
import { Banner } from "@/shared/ui/Banner";
import { Button } from "@/shared/ui/Button";
import { useToast } from "@/shared/ui/Toast";
import { getCorrections, reportCorrectionFixed } from "./eventConsoleApi";

/** 관리자가 고쳐 달라고 한 것 — 고친 뒤 [수정 완료]를 누르면 관리자가 확인한다 (docs/01 "수정 요청") */
export function CorrectionBanners({ event }: { event: EventPath }) {
  const queryClient = useQueryClient();
  const showToast = useToast();
  const key = eventPartKey(event, "corrections");
  const corrections = useQuery({ queryKey: key, queryFn: () => getCorrections(event) });
  const fix = useAction(async (correctionId: number) => {
    await reportCorrectionFixed(event, correctionId);
    await queryClient.invalidateQueries({ queryKey: key });
    showToast("수정 완료를 알렸습니다. 관리자가 확인합니다", "success");
  });

  return corrections.data?.map(({ correctionId, target, content, dueDate, fixed }) =>
    fixed ? (
      <Banner key={correctionId} title={`${CONTENT_TARGETS[target]} 수정을 관리자가 확인하고 있습니다`}>
        {content}
      </Banner>
    ) : (
      <Banner
        key={correctionId}
        tone="warning"
        title={`${formatMonthDayWeekday(dueDate)}까지 ${withObjectParticle(CONTENT_TARGETS[target])} 고쳐 주세요`}
        action={
          <Button variant="tertiary" size="medium" pending={fix.pending} onClick={() => fix.run(correctionId)}>
            수정 완료
          </Button>
        }
      >
        <span className="block break-words whitespace-pre-wrap">{content}</span>
        고치지 않으면 행사 페이지가 내려갈 수 있습니다.
      </Banner>
    ),
  );
}
