import { QrCode as QrIcon, Share2 } from "lucide-react";
import Link from "next/link";
import { formatMonthDay } from "@/shared/lib/koreanTime";
import { formatWon } from "@/shared/lib/money";
import { classNames } from "@/shared/lib/classNames";
import { bookingPaymentsHref, ticketHref } from "@/shared/navigation/bookingPages";
import { sessionsText } from "@/shared/ticket/ticketSessions";
import { Badge } from "@/shared/ui/Badge";
import { ButtonLink } from "@/shared/ui/Button";
import { IconButton } from "@/shared/ui/IconButton";
import type { BookingLine, EventCard, TicketLine } from "./ticketApi";

type ShareProps = { onShare: (ticketId: number) => void; sharePending: boolean };

/** 예매 카드 — 행사 하나. 안에서 예매 건으로 나뉜다 */
export function EventBookingCard({ card, ...share }: { card: EventCard } & ShareProps) {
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
        <BookingSection key={booking.bookingId} booking={booking} {...share} />
      ))}
    </article>
  );
}

function BookingSection({ booking, ...share }: { booking: BookingLine } & ShareProps) {
  return (
    <section className="flex flex-col gap-sm border-t border-border-subtle bg-bg-canvas px-md pt-sm pb-xs">
      <h3 className="text-caption text-text-secondary">
        예매번호 {booking.bookingNumber} · {formatMonthDay(booking.bookedAt)} 예매{booking.bundleName && ` · ${booking.bundleName}`}
      </h3>
      <ul className="flex flex-col gap-sm">
        {booking.tickets.map((ticket) => (
          <TicketRow key={ticket.ticketId} ticket={ticket} {...share} />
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
    </section>
  );
}

function TicketRow({ ticket, onShare, sharePending }: { ticket: TicketLine } & ShareProps) {
  const cancelled = ticket.status === "CANCELLED";
  // 묶음권에서 못 가는 날만 따로 적는다. 나머지 날은 카드 머리의 기간에 있다
  const missingDays = cancelled ? [] : ticket.sessions.filter((session) => session.forfeited || session.cancelled);
  // 수량형은 표기에 티켓 번호가 이미 들어 있다
  const numberShown = !ticket.label.endsWith(ticket.number);

  return (
    <li className="flex min-h-control-md items-center justify-between gap-sm">
      <div className="min-w-0">
        <p className={classNames("text-label-large", cancelled ? "text-text-tertiary" : "text-text-primary")}>{ticket.label}</p>
        {numberShown && <p className={classNames("font-mono text-code-small", cancelled ? "text-text-tertiary" : "text-text-secondary")}>{ticket.number}</p>}
        {!ticket.showsQr && <p className="text-body-small text-text-secondary">{ticket.statusLabel}</p>}
        {missingDays.map((session) => (
          <p key={`${session.date} ${session.startTime}`} className="text-body-small text-text-secondary">
            {formatMonthDay(session.date)} {session.cancelled ? "취소됨" : "포기"}
          </p>
        ))}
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
    </li>
  );
}
