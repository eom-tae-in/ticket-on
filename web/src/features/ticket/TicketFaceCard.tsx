import { longSessionsText } from "@/shared/ticket/ticketSessions";
import { QrCode } from "./QrCode";
import type { TicketFace } from "./ticketApi";

/** 티켓 한 장 — QR 아래에 자리를 가장 크게 둔다. 현장에서 자리를 찾는 데 쓴다 */
export function TicketFaceCard({ face, qrKey }: { face: TicketFace; qrKey: string }) {
  return (
    <article className="flex w-full flex-col items-center gap-xs rounded-xl bg-bg-surface p-xl text-center shadow-raised">
      <QrCode value={qrKey} label={`${face.zoneName} ${face.place} 입장 QR`} />
      <h2 className="text-display-large break-keep text-text-primary">{face.place}</h2>
      <p className="text-heading-small text-text-brand">{face.zoneName}</p>
      <div className="my-xs w-full border-t border-dashed border-border-default" />
      <p className="text-label-medium text-text-primary">{face.eventTitle}</p>
      <p className="text-body-small text-text-secondary">
        {longSessionsText(face.sessions)} · {face.venueName}
      </p>
      <p className="pt-xs text-caption text-text-secondary">QR이 잘 안 읽히면 화면 밝기를 올려 주세요</p>
    </article>
  );
}
