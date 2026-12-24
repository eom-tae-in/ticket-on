import { QrCode as QrIcon, Share2 } from "lucide-react";
import Link from "next/link";
import { formatMonthDay } from "@/shared/lib/koreanTime";
import { formatWon } from "@/shared/lib/money";
import { classNames } from "@/shared/lib/classNames";
import { bookingChangeHref, bookingPaymentsHref, cancellationHref, dayForfeitHref, qrReissueHref, ticketHref } from "@/shared/navigation/bookingPages";
import { sessionsText } from "@/shared/ticket/ticketSessions";
import { Badge } from "@/shared/ui/Badge";
import { Banner } from "@/shared/ui/Banner";
import { ButtonLink } from "@/shared/ui/Button";
import { IconButton } from "@/shared/ui/IconButton";
import { EntryNotes } from "./EntryNotes";
import type { BookingLine, EventCard, TicketLine } from "./ticketApi";

type ShareProps = { onShare: (ticketId: number) => void; sharePending: boolean };
/** 변경 · 취소처럼 예매를 바꾸는 버튼을 보이는지. 지난 예매에는 없다 */
type ChangeableProps = { changeable: boolean };

/** 예매 카드 — 행사 하나. 안에서 예매 건으로 나뉜다 */
export function EventBookingCard({ card, changeable, ...share }: { card: EventCard } & ChangeableProps & ShareProps) {
  // 예매 건이 하나면 변경을 카드 아래에 취소와 나란히 둔다. 여럿이면 어느 건인지 알 수 있게 건마다 둔다
  const only = card.bookings.length === 1 ? card.bookings[0] : undefined;
  const cancellable = changeable && card.bookings.some(hasValidTicket);
  return (
    <article className="overflow-hidden rounded-lg border border-border-subtle bg-bg-surface">
      <header className="flex flex-col gap-2xs p-md">
        <div className="flex items-start justify-between gap-sm">
          <h2 className="min-w-0 text-heading-small text-text-primary">{card.eventTitle}</h2>
          {card.validTicketCount > 0 && <Badge>총 {card.validTicketCount}장</Badge>}
        </div>
        <p className="text-body-small text-text-secondary">
          {sessionsText(card.sessions)} · {card.venueName}
        </p>
      </header>
      {card.bookings.map((booking) => (
        <BookingSection key={booking.bookingId} booking={booking} changeable={changeable} changeShown={!only} {...share} />
      ))}
      {cancellable && (
        <div className="flex gap-xs border-t border-border-subtle px-md py-sm *:flex-1">
          {only && !only.bundleName && (
            <ButtonLink href={bookingChangeHref(only.bookingId)} variant="secondary" size="medium">
              좌석·회차 변경
            </ButtonLink>
          )}
          <ButtonLink href={cancellationHref(card.publicAddress)} variant="secondary" size="medium">
            취소
          </ButtonLink>
        </div>
      )}
    </article>
  );
}

function hasValidTicket(booking: BookingLine): boolean {
  return booking.tickets.some((ticket) => ticket.status === "VALID");
}

type BookingSectionProps = { booking: BookingLine; changeShown: boolean } & ChangeableProps & ShareProps;

function BookingSection({ booking, changeable, changeShown, ...share }: BookingSectionProps) {
  const actionable = changeable && hasValidTicket(booking);
  return (
    <section className="flex flex-col gap-sm border-t border-border-subtle bg-bg-canvas px-md pt-sm pb-xs">
      <h3 className="text-caption text-text-secondary">
        예매번호 {booking.bookingNumber} · {formatMonthDay(booking.bookedAt)} 예매{booking.bundleName && ` · ${booking.bundleName}`}
      </h3>
      <ul className="flex flex-col gap-sm">
        {booking.tickets.map((ticket) => (
          <TicketRow key={ticket.ticketId} ticket={ticket} changeable={changeable} {...share} />
        ))}
      </ul>
      <div className="flex flex-wrap items-center justify-between gap-x-sm">
        <p className="text-label-medium text-text-primary">실 결제액 {formatWon(booking.netPaidAmount)}</p>
        <div className="-me-md">
          <ButtonLink href={bookingPaymentsHref(booking.bookingId)} variant="tertiary" size="medium">
            결제·환불 내역
          </ButtonLink>
        </div>
      </div>
      {actionable && (
        <div className="-mx-md -mt-xs flex flex-wrap">
          {changeShown && !booking.bundleName && (
            <ButtonLink href={bookingChangeHref(booking.bookingId)} variant="tertiary" size="medium">
              좌석·회차 변경
            </ButtonLink>
          )}
          <ButtonLink href={qrReissueHref(booking.bookingId)} variant="tertiary" size="medium">
            QR 재발행 신청
          </ButtonLink>
        </div>
      )}
    </section>
  );
}

function TicketRow({ ticket, changeable, onShare, sharePending }: { ticket: TicketLine } & ChangeableProps & ShareProps) {
  const cancelled = ticket.status === "CANCELLED";
  // 수량형은 표기에 티켓 번호가 이미 들어 있다
  const numberShown = !ticket.label.endsWith(ticket.number);

  return (
    <li className="flex flex-col gap-xs">
      <div className="flex min-h-control-md items-center justify-between gap-sm">
      <div className="min-w-0">
        <p className={classNames("text-label-large", cancelled ? "text-text-tertiary" : "text-text-primary")}>{ticket.label}</p>
        {numberShown && <p className={classNames("font-mono text-code-small", cancelled ? "text-text-tertiary" : "text-text-secondary")}>{ticket.number}</p>}
        {!ticket.showsQr && <p className="text-body-small text-text-secondary">{ticket.statusLabel}</p>}
        {/* 묶음권의 나머지 날은 카드 머리의 기간에 있다 */}
        {ticket.showsQr && <EntryNotes sessions={ticket.sessions} forfeitTextOf={(date) => forfeitTextOf(ticket, date)} />}
      </div>
      {ticket.showsQr && (
        <div className="flex shrink-0 gap-xs">
          <Link
            href={ticketHref(ticket.ticketId)}
            aria-label={`${ticket.label} QR 보기`}
            title="QR 보기"
            className="flex size-control-md items-center justify-center rounded-md bg-bg-neutral text-icon-primary hover:bg-bg-neutral-hover"
          >
            <QrIcon aria-hidden className="size-icon-lg" />
          </Link>
          <IconButton
            label={`${ticket.label} 공유`}
            variant="secondary"
            icon={<Share2 aria-hidden className="size-icon-lg" />}
            disabled={sharePending}
            onClick={() => onShare(ticket.ticketId)}
          />
        </div>
      )}
      </div>
      {changeable && ticket.forfeitableDates.length > 0 && (
        <Banner
          title={`${ticket.forfeitableDates.map(formatMonthDay).join("·")} 출연자가 바뀌었습니다`}
          action={
            <ButtonLink href={dayForfeitHref(ticket.ticketId)} variant="tertiary" size="medium">
              그날만 포기하고 환불받기
            </ButtonLink>
          }
        >
          그날 몫을 돌려드리고 10%를 배상합니다. 나머지 날은 그대로 들어갈 수 있습니다.
        </Banner>
      )}
    </li>
  );
}

/** 포기 · 29,833원 환불 + 배상 2,983원 */
function forfeitTextOf({ forfeitedDays }: TicketLine, date: string): string {
  const day = forfeitedDays.find((each) => each.date === date);
  return day ? `포기 · ${formatWon(day.refundAmount)} 환불 + 배상 ${formatWon(day.compensation)}` : "포기";
}
