"use client";

import { Check, ChevronLeft, ChevronRight, X } from "lucide-react";
import { useEffect, useRef } from "react";
import { classNames } from "@/shared/lib/classNames";
import { isScanned } from "@/shared/ticket/ticketSessions";
import { IconButton } from "@/shared/ui/IconButton";
import type { InvitationLine, ShowableTicket } from "./InvitationTickets";
import type { TicketFace } from "./ticketApi";
import { TicketFaceCard } from "./TicketFaceCard";
import { useSwiper } from "./useSwiper";

/** 이보다 많으면 동그라미가 한 줄에 들어가지 않아 숫자만 보인다 */
const LARGEST_DOTS = 10;

type InvitationPagerProps = {
  tickets: readonly ShowableTicket[];
  firstQrKey: string;
  faceOf: (ticket: InvitationLine) => TicketFace;
  onClose: () => void;
};

/** 차례로 넘기기 — QR을 화면 가득 보이고 옆으로 밀어 다음 장을 보인다. 이미 찍힌 티켓에는 체크를 붙인다 */
export function InvitationPager({ tickets, firstQrKey, faceOf, onClose }: InvitationPagerProps) {
  const { listProps, index, moveTo } = useSwiper(Math.max(0, tickets.findIndex(({ qrKey }) => qrKey === firstQrKey)));
  const pages = tickets.map((ticket) => {
    const face = faceOf(ticket);
    return { qrKey: ticket.qrKey, face, scanned: isScanned(face.sessions) };
  });
  const ref = useRef<HTMLDialogElement>(null);
  useEffect(() => {
    const dialog = ref.current;
    dialog?.showModal();
    return () => dialog?.close();
  }, []);

  return (
    <dialog
      ref={ref}
      aria-label="차례로 넘기기"
      onCancel={(event) => {
        event.preventDefault();
        onClose();
      }}
      className="mx-auto my-0 h-dvh max-h-[none] w-full max-w-[480px] overflow-y-auto bg-bg-canvas"
    >
      <div className="flex min-h-full flex-col gap-sm pb-xl">
        <header className="flex min-h-[56px] items-center justify-between ps-lg pe-2xs">
          <h1 className="text-heading-small text-text-primary">차례로 넘기기</h1>
          <div className="flex items-center gap-2xs">
            <p role="status" className="text-label-medium text-text-secondary">
              {index + 1} / {tickets.length}
            </p>
            <IconButton label="닫기" icon={<X aria-hidden className="size-icon-lg" />} onClick={onClose} />
          </div>
        </header>
        {tickets.length > 1 && tickets.length <= LARGEST_DOTS && (
          <ol aria-hidden className="flex justify-center gap-xs px-md">
            {pages.map(({ qrKey, scanned }, order) => (
              <li
                key={qrKey}
                className={classNames(
                  "flex size-icon-lg items-center justify-center rounded-full border-2",
                  scanned ? "bg-bg-success" : order === index ? "bg-bg-surface" : "bg-bg-subtle",
                  order === index ? "border-border-brand" : scanned ? "border-transparent" : "border-border-default",
                )}
              >
                {scanned && <Check className="size-icon-sm text-text-on-success" />}
              </li>
            ))}
          </ol>
        )}
        <ul
          {...listProps}
          aria-label="티켓"
          className="flex snap-x snap-mandatory overflow-x-auto overscroll-x-contain [scrollbar-width:none]"
        >
          {pages.map(({ qrKey, face }, order) => (
            <li key={qrKey} aria-hidden={order !== index || undefined} className="w-full shrink-0 snap-center px-xl pt-2xs pb-xs">
              <TicketFaceCard face={face} qrKey={qrKey} />
            </li>
          ))}
        </ul>
        {tickets.length > 1 && (
          <div className="flex items-center justify-between gap-xs px-xl">
            <IconButton
              label="앞 티켓"
              icon={<ChevronLeft aria-hidden className="size-icon-lg" />}
              disabled={index === 0}
              onClick={() => moveTo(index - 1)}
            />
            <p className="text-center text-caption text-text-secondary">옆으로 밀면 다음 장 · 찍힌 표에는 ✓가 붙습니다</p>
            <IconButton
              label="다음 티켓"
              icon={<ChevronRight aria-hidden className="size-icon-lg" />}
              disabled={index === tickets.length - 1}
              onClick={() => moveTo(index + 1)}
            />
          </div>
        )}
      </div>
    </dialog>
  );
}
