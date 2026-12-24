"use client";

import { useQueryClient } from "@tanstack/react-query";
import { eventKey, type EventPath } from "@/shared/event/organizerEventApi";
import { formatLongDate, formatTime } from "@/shared/lib/koreanTime";
import { useAction } from "@/shared/lib/useAction";
import { Banner } from "@/shared/ui/Banner";
import { Button } from "@/shared/ui/Button";
import { useToast } from "@/shared/ui/Toast";
import { resumeSales, type EventSales } from "./eventConsoleApi";

/** 판매가 멈춰 있으면 까닭과 다시 여는 버튼. 관리자가 멈췄으면 주최자는 다시 열 수 없다 */
export function SalesHoldBanner({ event, sales }: { event: EventPath; sales: EventSales }) {
  const queryClient = useQueryClient();
  const showToast = useToast();
  const resume = useAction(async () => {
    await resumeSales(event);
    await queryClient.invalidateQueries({ queryKey: eventKey(event) });
    showToast("판매를 다시 시작했습니다", "success");
  });

  if (sales.resumeOption === "NOT_PAUSED") {
    return null;
  }
  if (sales.resumeOption === "HELD_BY_ADMIN") {
    return (
      <Banner tone="danger" title="관리자 조치로 중단됨">
        조치가 풀리면 직접 판매를 재개할 수 있습니다.
      </Banner>
    );
  }
  return (
    <Banner
      tone="warning"
      title="판매가 멈춰 있습니다"
      action={
        <Button variant="tertiary" size="medium" pending={resume.pending} onClick={() => resume.run()}>
          판매 재개
        </Button>
      }
    >
      {[sales.pauseReason, sales.pausedAt && `${formatLongDate(sales.pausedAt)} ${formatTime(sales.pausedAt)}부터`].filter(Boolean).join(" · ")}
    </Banner>
  );
}
