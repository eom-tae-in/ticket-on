"use client";

import { useQuery } from "@tanstack/react-query";
import { useRouter } from "next/navigation";
import { useEffect, useState, type ReactNode } from "react";
import { ApiError } from "@/shared/api/ApiError";
import type { PublicEvent } from "@/shared/event/loadEvent";
import { Loading, QueryView } from "@/shared/layout/QueryView";
import { formatWon } from "@/shared/lib/money";
import { useSubmit } from "@/shared/lib/useSubmit";
import { deductionBasisOf } from "@/shared/ticket/refundBasis";
import { sessionsText } from "@/shared/ticket/ticketSessions";
import { Banner } from "@/shared/ui/Banner";
import { Button } from "@/shared/ui/Button";
import { CheckboxField } from "@/shared/ui/CheckboxField";
import { FormError } from "@/shared/ui/FormError";
import { SummaryRow } from "@/shared/ui/SummaryRow";
import { bookingStepHref, choseEnough, firstStepOf, type BookingTarget } from "./bookingTarget";
import { payInWindow } from "./payInWindow";
import { getBookingChange, requestBookingChange, type BookingChange, type ConsentItem } from "./paymentApi";
import { SeatHoldFrame } from "./SeatHoldFrame";
import type { SeatHold } from "./seatHoldApi";
import type { TossConfig } from "./tossConfig";
import { usePaymentFailure } from "./usePaymentFailure";
import { useSeatHold } from "./useSeatHold";

type ScreenProps = { event: PublicEvent; target: BookingTarget; toss: TossConfig };

/** 좌석 변경 · 계산 확인 — 환불과 새 결제를 그대로 보이고 결제창을 연다 (docs/08 "화면에 계산을 그대로 보여줍니다") */
export function ChangeConfirmScreen({ event, target, toss }: ScreenProps) {
  const router = useRouter();
  const seatHold = useSeatHold(target);
  const selectionHref = bookingStepHref(firstStepOf(event), target);

  // 새 자리를 다 고르지 않고 주소로 바로 들어왔거나, 잡아 둔 자리가 끝난 뒤에 돌아왔다
  const unready = seatHold.hold && !choseEnough(target, seatHold.hold.tickets.length);
  useEffect(() => {
    if (unready) {
      router.replace(selectionHref);
    }
  }, [unready, router, selectionHref]);

  return (
    <SeatHoldFrame
      title="좌석 변경"
      target={target}
      seatHold={seatHold}
      caption="새 좌석을 잡아 두는 남은 시간"
      backHref={selectionHref}
      reselectHref={selectionHref}
      cancelLabel="좌석 취소"
    >
      {(hold) => (unready ? <Loading /> : <ChangeContent key={hold.holdId} target={target} toss={toss} hold={hold} seatHold={seatHold} />)}
    </SeatHoldFrame>
  );
}

type ContentProps = { target: BookingTarget; toss: TossConfig; hold: SeatHold; seatHold: ReturnType<typeof useSeatHold> };

function ChangeContent({ target, toss, hold, seatHold }: ContentProps) {
  const [agreed, setAgreed] = useState<ConsentItem[]>([]);
  const [failure, setFailure] = usePaymentFailure();
  const query = useQuery({
    // 조기예매가 마감돼 정가로 바꾸면 금액이 달라진다
    queryKey: ["booking-change", hold.holdId, hold.totalPrice],
    queryFn: () => getBookingChange(hold.holdId),
    enabled: seatHold.lostMessage === undefined && !hold.awaitsRegularPriceConfirmation,
  });

  const payment = useSubmit(async (change: BookingChange) => {
    setFailure(undefined);
    try {
      setFailure(await payInWindow(toss, bookingStepHref("payment", target), () => requestBookingChange(change, agreed)));
      await seatHold.query.refetch();
    } catch (error) {
      if (error instanceof ApiError && error.code === "CHANGE_AMOUNT_CHANGED") {
        // 그사이 날짜가 바뀌어 공제가 달라졌다. 바뀐 금액을 보이고 다시 확인받는다
        await query.refetch();
      } else if (error instanceof ApiError && error.code === "REGULAR_PRICE_NOT_CONFIRMED") {
        await seatHold.query.refetch();
      }
      if (!seatHold.noticeLoss(error)) {
        throw error;
      }
    }
  });

  return (
    <QueryView query={query}>
      {(change) => (
        <form
          className="flex flex-1 flex-col bg-bg-surface"
          onSubmit={(submitted) => {
            submitted.preventDefault();
            payment.submit(change);
          }}
        >
          <div className="flex flex-1 flex-col gap-md px-lg pt-sm pb-xl">
            {failure !== undefined && (
              <Banner tone="danger" title="결제가 되지 않아 변경하지 않았습니다">
                {failure} 기존 티켓은 그대로이고, 새 좌석도 잡아 두었으니 다시 시도해 주세요.
              </Banner>
            )}
            {change.tickets.some((ticket) => ticket.refund.deductionExempt) && (
              <Banner title="공제가 면제된 티켓입니다">주최자 사정으로 붙은 면제는 바꾼 새 티켓에도 그대로 따라갑니다.</Banner>
            )}
            <ChangeSide
              title="지금 예매"
              sessions={change.tickets.map((ticket) => sessionsText(ticket.currentSessions))}
              labels={change.tickets.map((ticket) => ticket.currentLabel)}
              amountLabel="지금 취소하면 환불"
              amount={change.refundAmount}
            >
              {[...new Set(change.tickets.map((ticket) => `공제 ${deductionBasisOf(ticket.refund)}`))].join(", ")}
            </ChangeSide>
            <ChangeSide
              title="바꿀 좌석"
              sessions={change.tickets.map((ticket) => sessionsText(ticket.newSessions))}
              labels={change.tickets.map((ticket) => ticket.newLabel)}
              amountLabel="새로 결제"
              amount={change.paymentAmount}
            >
              {discountTextOf(change)}
            </ChangeSide>
            <dl className="flex flex-col gap-xs rounded-lg border border-border-default p-md">
              <SummaryRow label="환불">−{formatWon(change.refundAmount)}</SummaryRow>
              <SummaryRow label="결제">{formatWon(change.paymentAmount)}</SummaryRow>
              <div className="flex items-center justify-between border-t border-border-default pt-sm">
                <dt className="text-heading-small text-text-primary">{balanceLabelOf(change)}</dt>
                <dd className="text-heading-medium text-text-primary">{formatWon(change.additionalPayment || change.returnedToAudience)}</dd>
              </div>
            </dl>
            <div className="flex flex-col gap-2xs text-caption text-text-secondary">
              <p>취소 후 다시 예매하는 것과 동일한 금액입니다.</p>
              <p>기존 예매는 환불되고 새로 결제됩니다. 카드 내역에 환불과 결제가 각각 표시됩니다.</p>
            </div>
            <div className="flex flex-col">
              {change.consents.map(({ item, text }) => (
                <CheckboxField
                  key={item}
                  label={text}
                  checked={agreed.includes(item)}
                  onChange={(changed) => setAgreed(changed.target.checked ? [...agreed, item] : agreed.filter((each) => each !== item))}
                />
              ))}
            </div>
          </div>
          <div className="sticky bottom-0 z-10 flex flex-col gap-xs border-t border-border-subtle bg-bg-surface px-lg pt-sm pb-xl">
            <FormError error={payment.formError} />
            <Button
              type="submit"
              fullWidth
              pending={payment.pending}
              disabled={change.consents.some(({ item }) => !agreed.includes(item)) || seatHold.lostMessage !== undefined}
            >
              변경 확정
            </Button>
          </div>
        </form>
      )}
    </QueryView>
  );
}

type ChangeSideProps = {
  title: string;
  sessions: string[];
  labels: string[];
  amountLabel: string;
  amount: number;
  /** 금액 아래의 작은 글 */
  children?: ReactNode;
};

/** 바꾸기 전이나 후 한쪽 — 회차와 자리, 금액 */
function ChangeSide({ title, sessions, labels, amountLabel, amount, children }: ChangeSideProps) {
  return (
    <section className="flex flex-col gap-xs rounded-lg bg-bg-subtle p-md">
      <h2 className="text-label-medium text-text-secondary">{title}</h2>
      <p className="text-heading-small text-text-primary">
        {[...new Set(sessions)].join(", ")} · {countedLabels(labels)}
      </p>
      <dl>
        <SummaryRow label={amountLabel}>{formatWon(amount)}</SummaryRow>
      </dl>
      {children && <p className="text-caption text-text-secondary">{children}</p>}
    </section>
  );
}

/** R석 4열 5번, R석 4열 6번. 매수로 고른 것은 스탠딩 × 2 */
function countedLabels(labels: string[]): string {
  return [...new Set(labels)]
    .map((label) => {
      const count = labels.filter((each) => each === label).length;
      return count > 1 ? `${label} × ${count}` : label;
    })
    .join(", ");
}

function discountTextOf({ tickets }: BookingChange): string {
  const kinds = new Set(tickets.map((ticket) => ticket.discountKind));
  return [kinds.has("EARLY_BIRD") && "조기예매 가격입니다", kinds.has("COUPON") && "처음 예매에 쓴 쿠폰이 그대로 적용됩니다"]
    .filter(Boolean)
    .join(" · ");
}

function balanceLabelOf({ additionalPayment, returnedToAudience }: BookingChange): string {
  return additionalPayment > 0 ? "더 내는 돈" : returnedToAudience > 0 ? "돌려받는 돈" : "더 내거나 돌려받을 돈";
}
