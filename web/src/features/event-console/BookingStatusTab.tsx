"use client";

import { useQuery } from "@tanstack/react-query";
import { ChevronDown } from "lucide-react";
import { useState } from "react";
import { eventPartKey, type EventPath, type EventWizard } from "@/shared/event/organizerEventApi";
import { EventConsoleFrame } from "@/shared/layout/EventConsoleFrame";
import { QueryView } from "@/shared/layout/QueryView";
import { formatMonthDay, formatMonthDayWeekday, formatTime } from "@/shared/lib/koreanTime";
import { formatNumber, formatWon, formatWonShort } from "@/shared/lib/money";
import { issueInvitationsPage } from "@/shared/navigation/organizerPages";
import { useIsOwner } from "@/shared/organizer/useIsOwner";
import { Button, ButtonLink } from "@/shared/ui/Button";
import { Menu, type MenuItem } from "@/shared/ui/Menu";
import { ProgressBar } from "@/shared/ui/ProgressBar";
import { StatCard } from "@/shared/ui/StatCard";
import { AgeGroupCard } from "./AgeGroupCard";
import { percentOf } from "./bookingStatusText";
import { eventChangeItems } from "./changeMenus";
import { CorrectionBanners } from "./CorrectionBanners";
import { DiscountUse } from "./DiscountUse";
import { getBookingStatus, getEventSales, type BookingStatus } from "./eventConsoleApi";
import { PauseSalesDialog } from "./PauseSalesDialog";
import { PendingChangeBanners } from "./PendingChangeBanners";
import { SalesHoldBanner } from "./SalesHoldBanner";
import { SessionSalesList } from "./SessionSalesList";
import { ZoneSalesSection } from "./ZoneSalesSection";

const REFRESH_MILLISECONDS = 30_000;
/** 초대권을 발권할 수 있는 상태 — 마지막 회차가 끝날 때까지 */
const INVITABLE: readonly EventWizard["status"][] = ["AWAITING_OPEN", "ON_SALE", "SALES_PAUSED", "SALES_CLOSED"];

/** 예매 현황 — 판매를 시작한 행사의 첫 화면. 폰에서는 숫자 카드와 회차 목록만 먼저 보인다 */
export function BookingStatusTab({ event }: { event: EventPath }) {
  const status = useQuery({
    queryKey: eventPartKey(event, "booking-status"),
    queryFn: () => getBookingStatus(event),
    refetchInterval: REFRESH_MILLISECONDS,
  });
  const sales = useQuery({
    queryKey: eventPartKey(event, "sales"),
    queryFn: () => getEventSales(event),
    refetchInterval: REFRESH_MILLISECONDS,
  });
  const [pausing, setPausing] = useState(false);
  const isOwner = useIsOwner(event.organizerId);
  const changes: MenuItem[] = sales.data
    ? [
        ...(sales.data.pausable
          ? [{ label: "판매 중단", description: "잠시 멈추고 다시 열 수 있습니다", onSelect: () => setPausing(true) }]
          : []),
        ...eventChangeItems(event, sales.data.status, isOwner),
      ]
    : [];

  return (
    <EventConsoleFrame
      event={event}
      tab="bookings"
      action={
        sales.data && (
          <>
            {changes.length > 0 && (
              <Menu
                label="중단 · 변경 · 취소"
                align="end"
                items={changes}
                trigger={(button) => (
                  <Button {...button} variant="secondary" size="medium" trailingIcon={<ChevronDown aria-hidden className="size-icon-md" />}>
                    중단 · 변경
                  </Button>
                )}
              />
            )}
            {INVITABLE.includes(sales.data.status) && (
              <ButtonLink href={issueInvitationsPage(event.organizerId, event.eventId)} size="medium">
                초대권 발권
              </ButtonLink>
            )}
          </>
        )
      }
    >
      <div className="flex flex-col gap-xl">
        <CorrectionBanners event={event} />
        <PendingChangeBanners event={event} />
        {sales.data && <SalesHoldBanner event={event} sales={sales.data} />}
        <QueryView query={status}>{(loaded) => <Status event={event} status={loaded} />}</QueryView>
      </div>
      {pausing && <PauseSalesDialog event={event} onClose={() => setPausing(false)} />}
    </EventConsoleFrame>
  );
}

function Status({ event, status }: { event: EventPath; status: BookingStatus }) {
  return (
    <>
      <SalesStats status={status} />
      <div className="grid items-start gap-xl xl:grid-cols-[minmax(0,1fr)_320px]">
        <div className="flex min-w-0 flex-col gap-3xl">
          <SessionSalesList event={event} sessions={status.sessions} />
          <ZoneSalesSection status={status} />
          <DiscountUse earlyBirds={status.earlyBirds} coupons={status.coupons} />
        </div>
        <AgeGroupCard status={status} />
      </div>
      <p className="text-caption text-text-secondary">
        {formatMonthDayWeekday(status.countedAt)} {formatTime(status.countedAt)} 기준
      </p>
    </>
  );
}

function SalesStats({ status }: { status: BookingStatus }) {
  const { seats, sessions, soldTodayCount, netSalesWon, refundedWon, openAlertRequestCount, countedAt } = status;
  const ended = sessions.filter(({ state }) => state === "ENDED").at(-1);

  return (
    <div className="grid grid-cols-2 gap-sm md:gap-md xl:grid-cols-4">
      <StatCard
        label="판매"
        value={`${formatNumber(seats.soldCount)}석`}
        caption={`판매 가능 ${formatNumber(seats.sellableCount)}석 중 ${percentOf(seats)} · 오늘 +${formatNumber(soldTodayCount)}석`}
      >
        <ProgressBar label="판매율" value={seats.soldCount} max={Math.max(1, seats.sellableCount)} />
      </StatCard>
      <StatCard
        label="초대권"
        value={`${formatNumber(seats.invitedCount)}장`}
        caption={`관계자석 ${formatNumber(seats.withheldCount)}석 중 · 판매와 따로 셈`}
      />
      {openAlertRequestCount != null ? (
        <StatCard
          label="오픈 알림 신청"
          value={`${formatNumber(openAlertRequestCount)}명`}
          caption={`판매 가능 ${formatNumber(seats.sellableCount)}석 · 예매가 열리면 알림이 갑니다`}
        />
      ) : (
        <>
          {/* 폰에서는 오늘 몇 장 팔렸는지가 먼저다. 입장은 입장 현황에서 본다 */}
          <div className="flex md:hidden">
            <StatCard label="오늘 판매" value={`+${formatNumber(soldTodayCount)}석`} caption={`${formatMonthDay(countedAt)} 하루`} />
          </div>
          <div className="hidden md:flex">
            <StatCard
              label="입장 (지난 회차)"
              value={ended ? `${formatNumber(ended.enteredCount)}명` : "–"}
              caption={ended ? enteredText(ended) : "아직 끝난 회차가 없습니다"}
            />
          </div>
        </>
      )}
      <StatCard
        label="순매출"
        value={
          <>
            <span className="md:hidden">{formatWonShort(netSalesWon)}</span>
            <span className="hidden md:inline">{formatWon(netSalesWon)}</span>
          </>
        }
        caption={[refundedWon > 0 && `환불 ${formatWon(refundedWon)} 반영`, "결제 대기 제외"].filter(Boolean).join(" · ")}
      />
    </div>
  );
}

/** 3/10 · 티켓 87장 중 97% */
function enteredText({ date, enteredCount, ticketsToEnterCount }: BookingStatus["sessions"][number]): string {
  const tickets = `티켓 ${formatNumber(ticketsToEnterCount)}장`;
  return `${formatMonthDay(date)} · ${ticketsToEnterCount > 0 ? `${tickets} 중 ${Math.round((enteredCount / ticketsToEnterCount) * 100)}%` : tickets}`;
}
