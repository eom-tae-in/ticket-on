"use client";

import { CircleAlert } from "lucide-react";
import { useRouter } from "next/navigation";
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
  /** 뒤로 가기가 여는 주소. 없으면 회차 선택 */
  backHref?: string;
  /** 자리를 잃으면 이 화면에서 다시 고르지 않고 이 주소로 보낸다. 자리를 고르는 화면이 아닐 때 넣는다 */
  reselectHref?: string;
  /** 조기예매가 마감된 것을 담지 않는 버튼의 글자 */
  cancelLabel: string;
  children: (hold: SeatHold) => ReactNode;
};

/** 좌석 선택과 매수 선택이 함께 쓰는 틀 — 남은 시간, 시간 초과, 조기예매 마감 확인 */
export function SeatHoldFrame({ title, publicAddress, seatHold, caption, backHref, reselectHref, cancelLabel, children }: SeatHoldFrameProps) {
  const router = useRouter();
  const { query, hold, secondsLeft, lostMessage, change } = seatHold;
  const { run: restart, pending: restarting } = useAction(seatHold.restart);
  const sessionsHref = eventBookingHref(publicAddress);
  const awaiting = hold?.tickets.filter((ticket) => ticket.awaitsRegularPriceConfirmation) ?? [];

  return (
    <main className="mx-auto flex min-h-dvh w-full max-w-[480px] flex-col bg-bg-canvas">
      <TopAppBar title={title} backHref={backHref ?? sessionsHref} />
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
              <ButtonLink href={sessionsHref} variant="secondary" size="medium">
                회차 다시 선택
              </ButtonLink>
            }
          />
        </div>
      ) : (
        <Loading />
      )}
      {reselectHref ? (
        <Dialog
          open={lostMessage !== undefined}
          title="좌석이 해제되었습니다"
          onClose={() => router.replace(reselectHref)}
          actions={
            <ButtonLink href={reselectHref} replace size="medium">
              좌석 다시 고르기
            </ButtonLink>
          }
        >
          {lostMessage}
        </Dialog>
      ) : (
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
      )}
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
