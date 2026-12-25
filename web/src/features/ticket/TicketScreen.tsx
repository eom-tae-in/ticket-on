"use client";

import { useQuery } from "@tanstack/react-query";
import { ChevronLeft, ChevronRight, Share2 } from "lucide-react";
import { useState } from "react";
import { QueryView } from "@/shared/layout/QueryView";
import { MY_TICKETS_HREF } from "@/shared/navigation/bookingPages";
import { Button } from "@/shared/ui/Button";
import { IconButton } from "@/shared/ui/IconButton";
import { TopAppBar } from "@/shared/ui/TopAppBar";
import { ShareTicketSheet } from "./ShareTicketSheet";
import { getTicketQr, type QrTicket, type TicketQr } from "./ticketApi";
import { TicketFaceCard } from "./TicketFaceCard";
import { useSwiper } from "./useSwiper";

/** 티켓 — 연 티켓의 QR. 같은 예매 건의 다른 티켓은 옆으로 밀어 차례로 보인다 */
export function TicketScreen({ ticketId }: { ticketId: number }) {
  const query = useQuery({ queryKey: ["ticket-qr", ticketId], queryFn: () => getTicketQr(ticketId) });
  return (
    <main className="mx-auto flex min-h-dvh w-full max-w-[480px] flex-col bg-bg-canvas">
      <TopAppBar title="티켓" backHref={MY_TICKETS_HREF} />
      <QueryView query={query}>{(opened) => <TicketPager opened={opened} firstTicketId={ticketId} />}</QueryView>
    </main>
  );
}

function TicketPager({ opened: { tickets, transferNotice }, firstTicketId }: { opened: TicketQr; firstTicketId: number }) {
  const { listProps, index, moveTo } = useSwiper(Math.max(0, tickets.findIndex((ticket) => ticket.ticketId === firstTicketId)));
  const [sharing, setSharing] = useState<QrTicket>();
  const shown = tickets[Math.min(index, tickets.length - 1)];

  return (
    <div className="flex flex-1 flex-col gap-md pb-xl">
      <ul
        {...listProps}
        aria-label="같은 예매의 티켓"
        tabIndex={tickets.length > 1 ? 0 : undefined}
        className="flex snap-x snap-mandatory overflow-x-auto overscroll-x-contain [scrollbar-width:none]"
      >
        {tickets.map((ticket) => (
          <li key={ticket.ticketId} aria-hidden={ticket !== shown || undefined} className="w-full shrink-0 snap-center px-xl pt-sm pb-xs">
            <TicketFaceCard face={ticket.face} qrKey={ticket.qrKey} />
          </li>
        ))}
      </ul>
      {tickets.length > 1 && (
        <div className="flex items-center justify-center gap-md">
          <IconButton
            label="앞 티켓"
            icon={<ChevronLeft aria-hidden className="size-icon-lg" />}
            disabled={index === 0}
            onClick={() => moveTo(index - 1)}
          />
          <p role="status" className="text-label-medium text-text-primary">
            {tickets.length}장 중 {index + 1}번째
          </p>
          <IconButton
            label="다음 티켓"
            icon={<ChevronRight aria-hidden className="size-icon-lg" />}
            disabled={index === tickets.length - 1}
            onClick={() => moveTo(index + 1)}
          />
        </div>
      )}
      <div className="flex flex-col gap-md px-xl text-center">
        <p className="text-body-small text-text-secondary">입구에서 이 화면을 보여 주세요. 화면이 어두우면 밝기를 올려 주세요.</p>
        <Button
          variant="secondary"
          size="medium"
          fullWidth
          leadingIcon={<Share2 aria-hidden className="size-icon-md" />}
          onClick={() => setSharing(shown)}
        >
          이 표 공유
        </Button>
        <p className="text-caption text-text-secondary">{transferNotice}</p>
      </div>
      <ShareTicketSheet ticket={sharing} transferNotice={transferNotice} onClose={() => setSharing(undefined)} />
    </div>
  );
}
