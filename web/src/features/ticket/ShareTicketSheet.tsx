"use client";

import { Copy, Share2 } from "lucide-react";
import { sharedTicketHref } from "@/shared/navigation/bookingPages";
import { BottomSheet } from "@/shared/ui/BottomSheet";
import { Button } from "@/shared/ui/Button";
import { useToast } from "@/shared/ui/Toast";
import type { TicketFace } from "./ticketApi";

type ShareTicketSheetProps = {
  /** 나눌 티켓. 없으면 닫혀 있다 */
  ticket?: { qrKey: string; face: TicketFace };
  transferNotice?: string;
  onClose: () => void;
};

/** 티켓 한 장의 링크를 일행에게 보낸다. 먼저 스캔한 사람이 입장한다는 고지를 보내기 전에 보인다 */
export function ShareTicketSheet({ ticket, transferNotice, onClose }: ShareTicketSheetProps) {
  const showToast = useToast();
  const url = () => window.location.origin + sharedTicketHref(ticket!.qrKey);

  async function copy() {
    try {
      await navigator.clipboard.writeText(url());
      showToast("티켓 링크를 복사했습니다", "success");
      onClose();
    } catch {
      showToast("링크를 복사하지 못했습니다. 다시 시도해 주세요.", "error");
    }
  }

  async function send() {
    try {
      await navigator.share({ title: `${ticket!.face.eventTitle} ${ticket!.face.place}`, url: url() });
      onClose();
    } catch (error) {
      if (!(error instanceof DOMException && error.name === "AbortError")) {
        await copy();
      }
    }
  }

  return (
    <BottomSheet
      open={ticket !== undefined}
      title="표 공유"
      onClose={onClose}
      footer={
        <div className="flex w-full flex-col gap-xs">
          {typeof navigator !== "undefined" && "share" in navigator && (
            <Button fullWidth leadingIcon={<Share2 aria-hidden className="size-icon-md" />} onClick={send}>
              링크 보내기
            </Button>
          )}
          <Button variant="secondary" fullWidth leadingIcon={<Copy aria-hidden className="size-icon-md" />} onClick={copy}>
            링크 복사
          </Button>
        </div>
      }
    >
      {ticket && (
        <div className="flex flex-col gap-sm">
          <p className="text-heading-small text-text-primary">
            {ticket.face.zoneName} {ticket.face.place}
          </p>
          <p className="text-body-medium text-text-secondary">링크를 받은 분은 가입하지 않아도 이 표의 QR을 볼 수 있습니다. 취소와 변경은 할 수 없습니다.</p>
          <p className="text-body-small text-text-secondary">{transferNotice}</p>
        </div>
      )}
    </BottomSheet>
  );
}
