"use client";

import { useQuery } from "@tanstack/react-query";
import { CircleAlert, CircleCheck, X } from "lucide-react";
import Link from "next/link";
import { QueryView } from "@/shared/layout/QueryView";
import { formatWon } from "@/shared/lib/money";
import { MY_TICKETS_HREF, ticketHref } from "@/shared/navigation/bookingPages";
import { sessionText } from "@/shared/ticket/ticketSessions";
import { Banner } from "@/shared/ui/Banner";
import { ButtonLink } from "@/shared/ui/Button";
import { SummaryRow } from "@/shared/ui/SummaryRow";
import { TopAppBar } from "@/shared/ui/TopAppBar";
import { getBookingSummary, type BookingSummary } from "./paymentApi";

/** 예매 완료 */
export function BookingComplete({ bookingId }: { bookingId: number }) {
  const query = useQuery({ queryKey: ["booking-summary", bookingId], queryFn: () => getBookingSummary(bookingId) });
  return (
    <main className="mx-auto flex min-h-dvh w-full max-w-[480px] flex-col bg-bg-surface">
      <TopAppBar
        actions={
          <Link href="/" aria-label="닫기" className="flex size-control-md items-center justify-center rounded-md text-icon-primary hover:bg-bg-neutral">
            <X aria-hidden className="size-icon-lg" />
          </Link>
        }
      />
      <QueryView query={query}>{(booking) => (booking.refundedForError ? <Refunded booking={booking} /> : <Completed booking={booking} />)}</QueryView>
    </main>
  );
}

function Completed({ booking }: { booking: BookingSummary }) {
  return (
    <>
      <div className="flex flex-1 flex-col gap-xl px-lg py-2xl">
        <div className="flex flex-col items-center gap-sm text-center">
          <CircleCheck aria-hidden strokeWidth={1.25} className="size-5xl text-icon-success" />
          <h1 className="text-heading-xl text-text-primary">예매가 완료되었습니다</h1>
          <p className="text-body-medium text-text-secondary">예매 확인 문자를 {booking.bookerPhoneNumber}로 보냈습니다.</p>
        </div>
        <Summary booking={booking} />
        <Banner tone="neutral" title="QR을 미리 캡처해 두면 안심할 수 있어요">
          현장에서 인터넷이 불안정할 수 있습니다.
        </Banner>
      </div>
      <div className="sticky bottom-0 flex flex-col gap-xs border-t border-border-subtle bg-bg-surface px-lg pt-sm pb-lg">
        <ButtonLink href={ticketHref(booking.firstTicketId)} fullWidth>
          티켓 보기
        </ButtonLink>
        {booking.ticketLabels.length > 1 && (
          <ButtonLink href={MY_TICKETS_HREF} variant="tertiary" fullWidth>
            친구에게 표 나눠 주기
          </ButtonLink>
        )}
      </div>
    </>
  );
}

/** 결제는 됐지만 자리를 확정하지 못해 돌려준 예매. 예매되지 않았다는 것을 먼저 알린다 */
function Refunded({ booking }: { booking: BookingSummary }) {
  return (
    <div className="flex flex-1 flex-col gap-xl px-lg py-2xl">
      <div className="flex flex-col items-center gap-sm text-center">
        <CircleAlert aria-hidden strokeWidth={1.25} className="size-5xl text-icon-danger" />
        <h1 className="text-heading-xl text-text-primary">예매되지 않았습니다</h1>
        <p className="text-body-medium text-text-secondary">
          결제하는 사이 자리를 확정하지 못해 {formatWon(booking.paidAmount)}을 전액 환불했습니다. 불편을 드려 죄송합니다.
        </p>
      </div>
      <Summary booking={booking} />
      <ButtonLink href="/" variant="secondary" fullWidth>
        홈으로
      </ButtonLink>
    </div>
  );
}

function Summary({ booking }: { booking: BookingSummary }) {
  return (
    <section className="flex flex-col gap-xs rounded-lg bg-bg-subtle p-md">
      <h2 className="text-label-large text-text-primary">{booking.eventTitle}</h2>
      <dl className="flex flex-col gap-xs">
        <SummaryRow label="일시" wrap>
          {booking.sessions.map(sessionText).join(", ")}
        </SummaryRow>
        <SummaryRow label="좌석" wrap>
          {booking.ticketLabels.join(", ")}
        </SummaryRow>
        <SummaryRow label="예매번호">{booking.bookingNumber}</SummaryRow>
        <div className="flex items-center justify-between border-t border-border-default pt-sm">
          <dt className="text-heading-small text-text-primary">결제 금액</dt>
          <dd className="text-heading-medium text-text-primary">{formatWon(booking.paidAmount)}</dd>
        </div>
      </dl>
    </section>
  );
}
