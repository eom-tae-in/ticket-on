"use client";

import { CircleAlert } from "lucide-react";
import type { ReactNode } from "react";
import { eventBookingHref } from "@/shared/event/eventPages";
import { Loading } from "@/shared/layout/QueryView";
import { formatWon } from "@/shared/lib/money";
import { useAction } from "@/shared/lib/useAction";
import { Button, ButtonLink } from "@/shared/ui/Button";
import { Dialog } from "@/shared/ui/Dialog";
import { EmptyState } from "@/shared/ui/EmptyState";
import { Timer } from "@/shared/ui/Timer";
import { TopAppBar } from "@/shared/ui/TopAppBar";
import { cancelRegularPrice, confirmRegularPrice, type SeatHold } from "./seatHoldApi";
import type { useSeatHold } from "./useSeatHold";

type SeatHoldFrameProps = {
  title: string;
  publicAddress: string;
  seatHold: ReturnType<typeof useSeatHold>;
  /** 타이머 왼쪽 글 — 고른 회차 */
  caption: string;
  /** 조기예매가 마감된 것을 담지 않는 버튼의 글자 */
  cancelLabel: string;
  children: (hold: SeatHold) => ReactNode;
};

/** 좌석 선택과 매수 선택이 함께 쓰는 틀 — 남은 시간, 시간 초과, 조기예매 마감 확인 */
export function SeatHoldFrame({ title, publicAddress, seatHold, caption, cancelLabel, children }: SeatHoldFrameProps) {
  const { query, hold, secondsLeft, lostMessage, change } = seatHold;
  const { run: restart, pending: restarting } = useAction(seatHold.restart);
  const backHref = eventBookingHref(publicAddress);
  const awaiting = hold?.tickets.filter((ticket) => ticket.awaitsRegularPriceConfirmation) ?? [];

  return (
    <main className="mx-auto flex min-h-dvh w-full max-w-[480px] flex-col bg-bg-canvas">
      <TopAppBar title={title} backHref={backHref} />
      {hold && secondsLeft !== undefined ? (
        <>
          <div className="sticky top-0 z-10 flex min-h-4xl items-center justify-between gap-sm bg-bg-surface px-lg py-xs">
            <p className="min-w-0 text-body-small text-text-secondary">{caption}</p>
            <Timer secondsLeft={secondsLeft} />
          </div>
          {children(hold)}
        </>
      ) : query.isError ? (
        <div className="my-auto">
          <EmptyState
            icon={CircleAlert}
            title={query.error.message}
            action={
              <ButtonLink href={backHref} variant="secondary" size="medium">
                회차 다시 선택
              </ButtonLink>
            }
          />
        </div>
      ) : (
        <Loading />
      )}
      <Dialog
        open={lostMessage !== undefined}
        title={lostMessage ?? ""}
        onClose={restart}
        actions={
          <Button size="medium" pending={restarting} onClick={restart}>
            다시 선택하기
          </Button>
        }
      />
      <Dialog
        open={awaiting.length > 0 && lostMessage === undefined}
        title="조기예매가 방금 마감되었습니다"
        onClose={() => change({ send: cancelRegularPrice })}
        actions={
          <>
            <Button variant="secondary" size="medium" onClick={() => change({ send: cancelRegularPrice })}>
              {cancelLabel}
            </Button>
            <Button size="medium" onClick={() => change({ send: confirmRegularPrice })}>
              계속
            </Button>
          </>
        }
      >
        정가 {[...new Set(awaiting.map((ticket) => ticket.regularPrice))].map(formatWon).join(", ")}
        {awaiting.length > 1 && ` ${awaiting.length}장`}으로 진행하시겠습니까?
      </Dialog>
    </main>
  );
}
