"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import { ChevronRight, ExternalLink } from "lucide-react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { Card } from "@/shared/layout/Card";
import { QueryView } from "@/shared/layout/QueryView";
import { formatMonthDay, formatPeriod, formatTime } from "@/shared/lib/koreanTime";
import { formatNumber, formatWon } from "@/shared/lib/money";
import { useAction } from "@/shared/lib/useAction";
import { eventsPage } from "@/shared/navigation/organizerPages";
import { Banner } from "@/shared/ui/Banner";
import { Button, ButtonLink } from "@/shared/ui/Button";
import { Dialog } from "@/shared/ui/Dialog";
import { SummaryRow } from "@/shared/ui/SummaryRow";
import { useToast } from "@/shared/ui/Toast";
import type { StepProps } from "./EventSetup";
import { EVENT_TYPE_NAMES } from "./eventNames";
import {
  eventKey,
  eventListKey,
  eventPartKey,
  getFloorPlan,
  getPreviewPage,
  getSalesStartGaps,
  getSchedule,
  startSales,
  type EventPath,
  type SalesStartGap,
} from "./eventSetupApi";
import { SetupFrame, StepSection, StepTitle } from "./SetupFrame";
import { SETUP_STEPS, setupPage, stepIndexOf } from "./setupSteps";
import { summarizeZones, totalSeatsOf } from "./zoneSummary";

/** 7단계 검토 — 빠진 것을 보이고, 다 갖췄으면 판매를 시작한다 */
export function ReviewStep({ path, wizard }: StepProps) {
  const router = useRouter();
  const queryClient = useQueryClient();
  const showToast = useToast();
  const [confirming, setConfirming] = useState(false);
  // 다른 사람이 그 사이 고쳤을 수 있어 열 때마다 새로 묻는다
  const gaps = useQuery({ queryKey: eventPartKey(path, "sales-start"), queryFn: () => getSalesStartGaps(path) });
  const opensAt = wizard.bookingSettings.bookingOpensAt;
  const ready = gaps.data?.length === 0;

  const start = useAction(async () => {
    const { started, status } = await startSales(path);
    setConfirming(false);
    if (!started) {
      await queryClient.invalidateQueries({ queryKey: eventKey(path) });
      return;
    }
    showToast(status === "AWAITING_OPEN" ? "판매 대기로 바뀌었습니다. 예매 오픈 시각에 열립니다" : "판매를 시작했습니다", "success");
    router.push(eventsPage(path.organizerId));
    void queryClient.invalidateQueries({ queryKey: eventListKey(path.organizerId) });
  });

  return (
    <SetupFrame
      organizerId={path.organizerId}
      wizard={wizard}
      step="REVIEW"
      footnote={
        opensAt
          ? `판매 시작을 누르면 판매 대기로 바뀌고, ${formatMonthDay(opensAt)} ${formatTime(opensAt)}에 예매가 열립니다`
          : "판매 시작을 누르면 바로 예매가 열립니다"
      }
      finish={
        <Button size="medium" disabled={!ready} onClick={() => setConfirming(true)}>
          판매 시작
        </Button>
      }
    >
      <div className="flex flex-col gap-3xl">
        <StepTitle title="검토">판매를 시작하기 전에 마지막으로 확인합니다.</StepTitle>
        <QueryView query={gaps}>
          {(list) =>
            list.length > 0 ? (
              <GapList path={path} gaps={list} />
            ) : (
              <Banner tone="success" title="빠진 것이 없습니다">
                아래 내용을 확인하고 판매를 시작해 주세요.
              </Banner>
            )
          }
        </QueryView>
        <StepSection title="한눈에 보기">
          <Card>
            <Overview path={path} wizard={wizard} />
          </Card>
        </StepSection>
        <PreviewCard path={path} />
      </div>
      <Dialog
        open={confirming}
        title="판매를 시작할까요?"
        onClose={() => setConfirming(false)}
        actions={
          <>
            <Button variant="secondary" size="medium" onClick={() => setConfirming(false)}>
              취소
            </Button>
            <Button size="medium" pending={start.pending} onClick={start.run}>
              판매 시작하기
            </Button>
          </>
        }
      >
        {opensAt
          ? `${formatMonthDay(opensAt)} ${formatTime(opensAt)}에 예매가 열립니다. 열린 뒤에는 장소와 유형, 취소 규정을 바꿀 수 없습니다.`
          : "지금 바로 예매가 열립니다. 열린 뒤에는 장소와 유형, 취소 규정을 바꿀 수 없습니다."}
      </Dialog>
    </SetupFrame>
  );
}

function GapList({ path, gaps }: { path: EventPath; gaps: SalesStartGap[] }) {
  return (
    <div className="flex flex-col gap-md">
      <Banner tone="danger" title={`판매를 시작하려면 ${gaps.length}가지를 채워 주세요`}>
        빠진 항목을 누르면 그 단계로 바로 이동합니다.
      </Banner>
      <ul className="overflow-hidden rounded-lg border border-border-default">
        {gaps.map(({ requirement, step, stepNumber, message, names }) => (
          <li key={requirement} className="border-t border-border-subtle first:border-t-0">
            <Link
              href={setupPage(path.organizerId, path.eventId, step)}
              className="flex min-h-[64px] items-center gap-md px-md py-xs hover:bg-bg-subtle"
            >
              <span className="flex min-w-0 flex-1 flex-col gap-3xs">
                <span className="text-label-medium text-text-primary">{message}</span>
                <span className="text-caption text-text-secondary">
                  {[`${stepNumber}단계`, SETUP_STEPS[stepIndexOf(step)].label, names.join(", ")].filter(Boolean).join(" · ")}
                </span>
              </span>
              <ChevronRight aria-hidden className="size-icon-md shrink-0 text-icon-secondary" />
            </Link>
          </li>
        ))}
      </ul>
    </div>
  );
}

function Overview({ path, wizard }: StepProps) {
  const schedule = useQuery({ queryKey: eventPartKey(path, "schedule"), queryFn: () => getSchedule(path) });
  const floorPlan = useQuery({ queryKey: eventPartKey(path, "floor-plan"), queryFn: () => getFloorPlan(path) });
  const { type, categoryName, genreName, venueName } = wizard.basicInformation;
  const { bookingOpensAt, cancellationPolicyStandard } = wizard.bookingSettings;
  const dates = schedule.data?.dates ?? [];
  const sessionCount = dates.reduce((count, { sessions }) => count + sessions.length, 0);
  const zones = floorPlan.data ? summarizeZones(floorPlan.data) : [];

  return (
    <dl className="flex flex-col gap-2xs">
      <SummaryRow label="유형 · 카테고리">
        {EVENT_TYPE_NAMES[type]} · {genreName || categoryName}
      </SummaryRow>
      <SummaryRow label="장소">{venueName}</SummaryRow>
      <SummaryRow label="회차">
        {sessionCount > 0 ? `${sessionCount}회차 · ${formatPeriod(dates[0].date, dates[dates.length - 1].date)}` : "아직 없음"}
      </SummaryRow>
      <SummaryRow label="좌석">
        {zones.length > 0
          ? `회차마다 ${formatNumber(totalSeatsOf(zones))}석 (${zones.map(({ name, seatCount }) => `${name} ${formatNumber(seatCount)}`).join(" · ")})`
          : "아직 없음"}
      </SummaryRow>
      <SummaryRow label="가격">
        {zones.length > 0 ? zones.map(({ name, basePrice }) => `${name} ${formatWon(basePrice)}`).join(" · ") : "아직 없음"}
      </SummaryRow>
      <SummaryRow label="예매 오픈">
        {bookingOpensAt ? `${formatMonthDay(bookingOpensAt)} ${formatTime(bookingOpensAt)}` : "판매 시작을 누르는 순간"}
      </SummaryRow>
      <SummaryRow label="취소 규정">{cancellationPolicyStandard ? "소비자분쟁해결기준 그대로" : "기준보다 관객에게 유리하게 바꿈"}</SummaryRow>
    </dl>
  );
}

/** 누르는 순간 새 창이 열리게 주소를 먼저 받아 둔다. 주소는 행사마다 하나라 다시 받아도 같다 */
function PreviewCard({ path }: { path: EventPath }) {
  const preview = useQuery({ queryKey: eventPartKey(path, "preview"), queryFn: () => getPreviewPage(path), staleTime: Infinity });

  return (
    <Card
      title="관객 화면 미리보기"
      action={
        preview.data && (
          <ButtonLink
            href={preview.data}
            target="_blank"
            prefetch={false}
            variant="secondary"
            size="medium"
            trailingIcon={<ExternalLink aria-hidden className="size-icon-md" />}
          >
            미리보기 열기
          </ButtonLink>
        )
      }
    >
      <p className="text-body-small text-text-secondary">관객이 보는 행사 상세를 그대로 엽니다. 이 링크로는 예매가 되지 않습니다.</p>
      {preview.isError && <Banner tone="danger" title={preview.error.message} />}
    </Card>
  );
}
