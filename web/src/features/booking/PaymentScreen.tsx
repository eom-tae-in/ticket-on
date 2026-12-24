"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import { ImageOff } from "lucide-react";
import Image from "next/image";
import { useRouter } from "next/navigation";
import { useEffect, useState, type ReactNode } from "react";
import { ApiError } from "@/shared/api/ApiError";
import type { PublicEvent } from "@/shared/event/loadEvent";
import { Loading, QueryView } from "@/shared/layout/QueryView";
import { groupBy } from "@/shared/lib/groupBy";
import { formatWon } from "@/shared/lib/money";
import { useSubmit } from "@/shared/lib/useSubmit";
import { Banner } from "@/shared/ui/Banner";
import { Button } from "@/shared/ui/Button";
import { CheckboxField } from "@/shared/ui/CheckboxField";
import { FormError } from "@/shared/ui/FormError";
import { SummaryRow } from "@/shared/ui/SummaryRow";
import { TextField } from "@/shared/ui/TextField";
import { bookingStepHref, firstStepOf, type BookingTarget } from "./bookingTarget";
import { getPaymentForm, requestBooking, settlePayment, type ConsentItem, type PaymentForm } from "./paymentApi";
import { forgetPaymentFailure, keptPaymentFailure } from "./paymentFailure";
import { PaymentWindowError, preparePaymentWindow } from "./paymentWindow";
import { pricedGroupsOf } from "./pricedGroups";
import { SeatHoldFrame } from "./SeatHoldFrame";
import type { SeatHold } from "./seatHoldApi";
import { sessionLabelOf } from "./sessionLabel";
import type { TossConfig } from "./tossConfig";
import { useSeatHold } from "./useSeatHold";

/** 쿠폰 때문에 난 오류는 쿠폰 칸 아래에 보인다 */
const COUPON_ERRORS = {
  COUPON_NOT_USABLE_FOR_EVENT: "couponCode",
  COUPON_USES_EXHAUSTED: "couponCode",
  COUPON_ALREADY_USED: "couponCode",
};

type ScreenProps = { event: PublicEvent; target: BookingTarget; toss: TossConfig };

/** 결제 — 쿠폰, 예매자 확인, 동의, 결제창 열기. 잡아 둔 자리의 남은 시간이 이어진다 */
export function PaymentScreen({ event, target, toss }: ScreenProps) {
  const router = useRouter();
  const seatHold = useSeatHold(target);
  const selectionHref = bookingStepHref(firstStepOf(event, target.bundleProductId), target);

  // 자리를 고르지 않고 주소로 바로 들어왔거나, 잡아 둔 자리가 끝난 뒤에 돌아왔다
  const empty = seatHold.hold?.tickets.length === 0;
  useEffect(() => {
    if (empty) {
      router.replace(selectionHref);
    }
  }, [empty, router, selectionHref]);

  return (
    <SeatHoldFrame
      title="결제"
      publicAddress={event.publicAddress}
      seatHold={seatHold}
      caption="좌석을 잡아 두는 남은 시간"
      backHref={selectionHref}
      reselectHref={selectionHref}
      cancelLabel="좌석 취소"
    >
      {(hold) => (empty ? <Loading /> : <PaymentContent key={hold.holdId} event={event} target={target} toss={toss} hold={hold} seatHold={seatHold} />)}
    </SeatHoldFrame>
  );
}

type ContentProps = ScreenProps & { hold: SeatHold; seatHold: ReturnType<typeof useSeatHold> };

function PaymentContent({ event, target, toss, hold, seatHold }: ContentProps) {
  const client = useQueryClient();
  const [couponCode, setCouponCode] = useState<string>();
  const [agreed, setAgreed] = useState<ConsentItem[]>([]);
  const [failure, setFailure] = useState(keptPaymentFailure);
  useEffect(forgetPaymentFailure, []);

  // 결제창에서 브라우저의 뒤로 가기로 돌아오면 누르던 순간의 화면이 되살아난다. 남은 시간과 버튼이 맞지 않아 새로 부른다
  useEffect(() => {
    const reload = (shown: PageTransitionEvent) => shown.persisted && window.location.reload();
    window.addEventListener("pageshow", reload);
    return () => window.removeEventListener("pageshow", reload);
  }, []);

  // 조기예매가 마감돼 정가로 바꾸거나 티켓을 놓으면 금액이 달라진다
  const formKey = (coupon?: string) => ["payment-form", hold.holdId, hold.tickets.length, hold.totalPrice, coupon];
  const query = useQuery({
    queryKey: formKey(couponCode),
    queryFn: () => getPaymentForm(hold.holdId, couponCode),
    // 정가로 진행할지 고르기 전에는 금액이 정해지지 않는다
    enabled: seatHold.lostMessage === undefined && !hold.awaitsRegularPriceConfirmation,
    placeholderData: (previous) => previous,
  });

  const coupon = useSubmit(
    async (code: string) => {
      const form = await getPaymentForm(hold.holdId, code);
      client.setQueryData(formKey(code), form);
      setCouponCode(code);
    },
    { fieldOfCode: COUPON_ERRORS },
  );

  const payment = useSubmit(
    async () => {
      setFailure(undefined);
      try {
        const openWindow = await preparePaymentWindow(toss);
        const request = await requestBooking(hold.holdId, agreed, couponCode);
        try {
          await openWindow(request, new URL(bookingStepHref("payment", target), window.location.origin).toString());
        } catch (error) {
          if (!(error instanceof PaymentWindowError)) {
            throw error;
          }
          const { status, failureMessage } = await settlePayment({
            result: "fail",
            bookingNumber: request.bookingNumber,
            code: error.code,
            message: error.message,
          });
          setFailure(status === "FAILED" ? (failureMessage ?? error.message) : undefined);
          await seatHold.query.refetch();
        }
      } catch (error) {
        if (error instanceof ApiError && error.code in COUPON_ERRORS) {
          // 그사이 쿠폰을 쓸 수 없게 됐다. 쿠폰 없는 금액을 다시 보인다
          setCouponCode(undefined);
        } else if (error instanceof ApiError && error.code === "REGULAR_PRICE_NOT_CONFIRMED") {
          await seatHold.query.refetch();
        }
        if (!seatHold.noticeLoss(error)) {
          throw error;
        }
      }
    },
    { fieldOfCode: COUPON_ERRORS },
  );

  return (
    <QueryView query={query}>
      {(form) => (
        <form
          className="flex flex-1 flex-col"
          onSubmit={(submitted) => {
            submitted.preventDefault();
            payment.submit();
          }}
        >
          <div className="flex flex-col gap-md bg-bg-surface px-lg pt-md pb-xl">
            {failure !== undefined && (
              <Banner tone="danger" title="결제가 되지 않았습니다">
                {failure} 좌석은 그대로 잡아 두었으니 다시 결제해 주세요.
              </Banner>
            )}
            <EventSummary event={event} target={target} form={form} />
          </div>
          <Section title="쿠폰">
            <CouponField
              appliedCode={couponCode}
              earlyBirdBetter={couponCode !== undefined && !form.couponApplied}
              error={coupon.fieldErrors.couponCode ?? payment.fieldErrors.couponCode ?? coupon.formError?.message}
              pending={coupon.pending}
              onApply={coupon.submit}
              onRemove={() => setCouponCode(undefined)}
            />
          </Section>
          <Section title="예매자 정보">
            <dl className="grid grid-cols-[auto_1fr] gap-x-xl gap-y-sm text-body-medium">
              <dt className="text-text-secondary">이름</dt>
              <dd className="text-text-primary">{form.bookerName}</dd>
              <dt className="text-text-secondary">휴대폰</dt>
              <dd className="text-text-primary">{form.bookerPhoneNumber}</dd>
            </dl>
            <p className="text-body-small text-text-secondary">계정 정보로 자동 입력됩니다. 공연 변경 안내는 이 번호로 문자를 보냅니다.</p>
          </Section>
          <Section title="결제 금액">
            <dl className="flex flex-col gap-xs">
              {pricedGroupsOf(form.tickets).map(({ key, label, amount }) => (
                <SummaryRow key={key} label={label}>
                  {formatWon(amount)}
                </SummaryRow>
              ))}
              <SummaryRow label="쿠폰">
                <span className="text-text-brand">
                  {form.couponDiscount > 0 && "−"}
                  {formatWon(form.couponDiscount)}
                </span>
              </SummaryRow>
              <div className="flex items-center justify-between border-t border-border-default pt-sm">
                <dt className="text-heading-small text-text-primary">결제 금액</dt>
                <dd className="text-heading-medium text-text-primary">{formatWon(form.totalPrice)}</dd>
              </div>
            </dl>
          </Section>
          <Section title="동의">
            <div className="flex flex-col">
              {form.consents.map(({ item, text }) => (
                <CheckboxField
                  key={item}
                  label={text}
                  checked={agreed.includes(item)}
                  onChange={(changed) => setAgreed(changed.target.checked ? [...agreed, item] : agreed.filter((each) => each !== item))}
                />
              ))}
            </div>
          </Section>
          <div className="sticky bottom-0 z-10 mt-auto flex flex-col gap-xs border-t border-border-subtle bg-bg-surface px-lg pt-sm pb-xl">
            <p className="text-caption text-text-secondary">
              ticket-on은 통신판매중개자로서 통신판매의 당사자가 아닙니다. 행사의 내용과 진행에 대한 책임은 주최자에게 있습니다.
            </p>
            <FormError error={payment.formError} />
            <Button
              type="submit"
              fullWidth
              pending={payment.pending || query.isPlaceholderData}
              disabled={form.consents.some(({ item }) => !agreed.includes(item)) || seatHold.lostMessage !== undefined}
            >
              {formatWon(form.totalPrice)} 결제하기
            </Button>
          </div>
        </form>
      )}
    </QueryView>
  );
}

function Section({ title, children }: { title: string; children: ReactNode }) {
  return (
    <section className="flex flex-col gap-sm border-t-8 border-bg-subtle bg-bg-surface px-lg py-xl">
      <h2 className="text-heading-small text-text-primary">{title}</h2>
      {children}
    </section>
  );
}

function EventSummary({ event, target, form }: { event: PublicEvent; target: BookingTarget; form: PaymentForm }) {
  const places = groupBy(form.tickets, (ticket) => ticket.place);
  return (
    <div className="flex items-start gap-sm">
      <div className="relative flex aspect-3/4 w-[60px] shrink-0 items-center justify-center overflow-hidden rounded-sm bg-bg-subtle">
        {event.posterUrl ? (
          <Image src={event.posterUrl} alt="" fill unoptimized className="object-cover" />
        ) : (
          <ImageOff aria-hidden className="size-icon-lg text-icon-disabled" />
        )}
      </div>
      <div className="flex min-w-0 flex-col gap-2xs">
        <h2 className="text-label-large text-text-primary">{event.title}</h2>
        <p className="text-body-small text-text-secondary">
          {sessionLabelOf(event, target)} · {event.venueName}
        </p>
        <p className="text-body-small text-text-secondary">
          {places.map(([place, tickets]) => (tickets.length > 1 ? `${place} × ${tickets.length}` : place)).join(", ")}
        </p>
      </div>
    </div>
  );
}

type CouponFieldProps = {
  appliedCode?: string;
  /** 쿠폰을 넣었지만 조기예매가 더 싸서 쓰지 않았다 */
  earlyBirdBetter: boolean;
  error?: string;
  pending: boolean;
  onApply: (code: string) => void;
  onRemove: () => void;
};

function CouponField({ appliedCode, earlyBirdBetter, error, pending, onApply, onRemove }: CouponFieldProps) {
  const [typed, setTyped] = useState("");
  const code = typed.trim();
  const apply = () => code && onApply(code);

  return (
    <>
      <TextField
        label="쿠폰 코드"
        labelHidden
        placeholder="쿠폰 코드 입력"
        autoComplete="off"
        autoCapitalize="characters"
        value={appliedCode ?? typed}
        readOnly={appliedCode !== undefined}
        error={error}
        onChange={(changed) => setTyped(changed.target.value)}
        onKeyDown={(pressed) => {
          // 결제 요청으로 넘어가지 않고 쿠폰만 적용한다
          if (pressed.key === "Enter" && !pressed.nativeEvent.isComposing) {
            pressed.preventDefault();
            apply();
          }
        }}
        beside={
          appliedCode === undefined ? (
            <Button variant="secondary" pending={pending} onClick={apply}>
              적용
            </Button>
          ) : (
            <Button variant="secondary" onClick={onRemove}>
              빼기
            </Button>
          )
        }
      />
      <p role="status" className="text-body-small text-text-secondary">
        {earlyBirdBetter
          ? "조기예매가 더 유리해 쿠폰은 쓰지 않았습니다."
          : "조기예매와 쿠폰은 함께 쓸 수 없습니다. 둘 중 더 유리한 하나가 자동으로 적용됩니다."}
      </p>
    </>
  );
}
