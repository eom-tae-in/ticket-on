"use client";

import { QrCode as QrIcon, Share2 } from "lucide-react";
import { useState } from "react";
import type { components } from "@/shared/api/schema";
import { formatLongMonthDay } from "@/shared/lib/koreanTime";
import { classNames } from "@/shared/lib/classNames";
import { isScanned, longSessionsText } from "@/shared/ticket/ticketSessions";
import { Badge } from "@/shared/ui/Badge";
import { Button } from "@/shared/ui/Button";
import { IconButton } from "@/shared/ui/IconButton";
import { InvitationPager } from "./InvitationPager";
import { ShareTicketSheet } from "./ShareTicketSheet";
import type { TicketFace } from "./ticketApi";
import { TicketFaceCard } from "./TicketFaceCard";

export type OpenedInvitation = components["schemas"]["OpenedInvitationResponse"];
export type InvitationLine = OpenedInvitation["tickets"][number];
/** QR을 보일 수 있는 티켓 */
export type ShowableTicket = InvitationLine & { qrKey: string };

const TRANSFER_NOTICE = "링크를 받은 사람은 누구나 이 QR로 입장할 수 있습니다. 다른 사람에게 보내지 마세요.";

/** 초대권의 티켓 — 개별이면 그 한 장의 QR, 단체면 담당자가 나누는 목록 */
export function InvitationTickets({ invitation }: { invitation: OpenedInvitation }) {
  const { kind, recipient, eventTitle, venueName, tickets } = invitation;
  const sessions = invitation.sessions.filter(({ cancelled }) => !cancelled);
  const cancelledSessions = invitation.sessions.filter(({ cancelled }) => cancelled);
  const [shownKey, setShownKey] = useState<string>();
  const [sharing, setSharing] = useState<ShowableTicket>();

  const showable = tickets.filter(isShowable);
  const live = tickets.filter(({ status }) => status !== "CANCELLED");
  const recalledCount = tickets.length - live.length;
  // 좌석이 없는 구역은 자리 대신 티켓 번호가 온다
  const unit = tickets.every(({ place, number }) => place === number) ? "장" : "석";
  const faceOf = ({ zoneName, place, enteredSessionIds }: InvitationLine): TicketFace => ({
    eventTitle,
    venueName,
    sessions: sessions.map((session) => ({ ...session, forfeited: false, entered: enteredSessionIds.includes(session.sessionId) })),
    zoneName,
    place,
  });
  const cancelledNotice =
    cancelledSessions.length > 0 && `${cancelledSessions.map(({ date }) => formatLongMonthDay(date)).join(", ")} 회차는 취소됐습니다.`;

  if (kind === "INDIVIDUAL" && showable.length === 1) {
    return (
      <div className="flex flex-col gap-md pt-md text-center">
        <h1 className="sr-only">초대권</h1>
        <TicketFaceCard face={faceOf(showable[0])} qrKey={showable[0].qrKey} />
        {cancelledNotice && <p className="text-body-small text-text-danger">{cancelledNotice}</p>}
        <p className="text-body-small text-text-secondary">가입하지 않아도 이 화면을 입구에서 보여 주면 됩니다.</p>
        <p className="text-caption text-text-secondary">{TRANSFER_NOTICE}</p>
      </div>
    );
  }
  if (shownKey) {
    return (
      <InvitationPager
        tickets={showable}
        firstQrKey={shownKey}
        faceOf={faceOf}
        onClose={() => setShownKey(undefined)}
      />
    );
  }
  return (
    <div className="flex flex-1 flex-col gap-md pt-md">
      <div className="-mx-2xs flex flex-col gap-3xs">
        <div className="flex flex-wrap items-baseline gap-x-xs">
          <h1 className="text-heading-large break-keep text-text-primary">
            {recipient} · {live.length}
            {unit}
          </h1>
          {recalledCount > 0 && <p className="text-caption text-text-secondary">회수 {recalledCount}</p>}
        </div>
        <p className="text-label-medium text-text-primary">{eventTitle}</p>
        <p className="text-body-small text-text-secondary">
          {longSessionsText(sessions)} · {venueName}
        </p>
        {cancelledNotice && <p className="text-body-small text-text-danger">{cancelledNotice}</p>}
      </div>
      <ul aria-label="티켓" className="-mx-xs flex flex-col rounded-lg bg-bg-surface p-xs">
        {tickets.map((ticket) => (
          <TicketRow
            key={ticket.number}
            ticket={ticket}
            scanned={isScanned(faceOf(ticket).sessions)}
            onShow={() => setShownKey(ticket.qrKey ?? undefined)}
            onShare={setSharing}
          />
        ))}
      </ul>
      {showable.length > 0 && (
        <div className="sticky bottom-0 -mx-xl mt-auto -mb-xl flex flex-col gap-xs bg-bg-surface px-lg pt-sm pb-xl">
          <p className="text-caption text-text-secondary">다 같이 들어갈 땐 QR을 한 장씩 넘겨 보여 주세요.</p>
          <Button fullWidth onClick={() => setShownKey(showable[0].qrKey)}>
            차례로 넘기기
          </Button>
        </div>
      )}
      <ShareTicketSheet
        ticket={sharing && { qrKey: sharing.qrKey, face: faceOf(sharing) }}
        transferNotice="링크를 받은 사람은 누구나 이 표로 입장할 수 있습니다. 먼저 스캔한 사람이 들어갑니다."
        onClose={() => setSharing(undefined)}
      />
    </div>
  );
}

function isShowable(ticket: InvitationLine): ticket is ShowableTicket {
  return !!ticket.qrKey;
}

type TicketRowProps = {
  ticket: InvitationLine;
  /** 입구에서 이미 찍었는지 */
  scanned: boolean;
  onShow: () => void;
  onShare: (ticket: ShowableTicket) => void;
};

function TicketRow({ ticket, scanned, onShow, onShare }: TicketRowProps) {
  const { zoneName, place, number, status, statusLabel } = ticket;
  const cancelled = status === "CANCELLED";
  const name = `${zoneName} ${place}`;

  return (
    <li className="flex min-h-[60px] items-center gap-xs px-xs">
      <div className="min-w-0 flex-1">
        <p className={classNames("text-label-large break-keep", cancelled ? "text-text-tertiary" : "text-text-primary")}>{name}</p>
        <p className={classNames("text-caption", cancelled ? "text-text-tertiary" : "text-text-secondary")}>{cancelled ? statusLabel : number}</p>
      </div>
      {status === "PERFORMANCE_ENDED" ? <Badge>{statusLabel}</Badge> : !cancelled && scanned && <Badge tone="success">✓ 입장 완료</Badge>}
      {isShowable(ticket) && (
        <>
          <IconButton variant="secondary" label={`${name} QR 보기`} icon={<QrIcon aria-hidden className="size-icon-lg" />} onClick={onShow} />
          <IconButton
            variant="secondary"
            label={`${name} 공유`}
            icon={<Share2 aria-hidden className="size-icon-lg" />}
            onClick={() => onShare(ticket)}
          />
        </>
      )}
    </li>
  );
}
