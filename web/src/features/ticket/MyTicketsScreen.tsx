"use client";

import { useQuery } from "@tanstack/react-query";
import { Ticket } from "lucide-react";
import Link from "next/link";
import { useState } from "react";
import { QueryView } from "@/shared/layout/QueryView";
import { classNames } from "@/shared/lib/classNames";
import { useAction } from "@/shared/lib/useAction";
import { MY_TICKETS_HREF } from "@/shared/navigation/bookingPages";
import { ButtonLink } from "@/shared/ui/Button";
import { EmptyState } from "@/shared/ui/EmptyState";
import { TopAppBar } from "@/shared/ui/TopAppBar";
import { EventBookingCard } from "./EventBookingCard";
import { ShareTicketSheet } from "./ShareTicketSheet";
import { BOOKING_HISTORY_KEY, getBookingHistory, getTicketQr, type QrTicket } from "./ticketApi";

export type HistoryTab = "upcoming" | "past";

const TABS: { tab: HistoryTab; label: string; href: string }[] = [
  { tab: "upcoming", label: "다가오는 예매", href: MY_TICKETS_HREF },
  { tab: "past", label: "지난 예매", href: `${MY_TICKETS_HREF}?tab=past` },
];

/** 내 티켓 — 산 표를 행사로 묶고 예매 건으로 나눠 보인다 */
export function MyTicketsScreen({ tab }: { tab: HistoryTab }) {
  const query = useQuery({ queryKey: BOOKING_HISTORY_KEY, queryFn: getBookingHistory });
  const [sharing, setSharing] = useState<{ ticket: QrTicket; transferNotice: string }>();
  const { run: share, pending } = useAction(async (ticketId: number) => {
    const { tickets, transferNotice } = await getTicketQr(ticketId);
    const ticket = tickets.find((each) => each.ticketId === ticketId);
    setSharing(ticket && { ticket, transferNotice });
  });

  return (
    <main className="mx-auto flex min-h-dvh w-full max-w-[480px] flex-col bg-bg-canvas">
      <TopAppBar title="내 티켓" backHref="/" />
      <nav aria-label="예매 나누기" className="flex border-b border-border-subtle bg-bg-surface px-lg">
        {TABS.map(({ tab: each, label, href }) => (
          <Link
            key={each}
            href={href}
            replace
            aria-current={each === tab ? "page" : undefined}
            className={classNames(
              "-mb-px flex min-h-control-md flex-1 items-center justify-center border-b-2",
              each === tab ? "border-border-brand text-label-medium text-text-primary" : "border-transparent text-body-medium text-text-secondary",
            )}
          >
            {label}
          </Link>
        ))}
      </nav>
      <QueryView query={query}>
        {(history) =>
          history[tab].length > 0 ? (
            <div className="flex flex-col gap-md p-md">
              {history[tab].map((card) => (
                <EventBookingCard key={card.publicAddress} card={card} changeable={tab === "upcoming"} onShare={share} sharePending={pending} />
              ))}
            </div>
          ) : (
            <div className="flex flex-1 items-center bg-bg-surface">
              {tab === "upcoming" ? (
                <EmptyState
                  icon={Ticket}
                  title="다가오는 예매가 없습니다"
                  description="관심 있는 공연을 찾아 예매해 보세요."
                  action={
                    <ButtonLink href="/" variant="secondary" size="medium">
                      공연 둘러보기
                    </ButtonLink>
                  }
                />
              ) : (
                <EmptyState icon={Ticket} title="지난 예매가 없습니다" />
              )}
            </div>
          )
        }
      </QueryView>
      <ShareTicketSheet ticket={sharing?.ticket} transferNotice={sharing?.transferNotice} onClose={() => setSharing(undefined)} />
    </main>
  );
}
