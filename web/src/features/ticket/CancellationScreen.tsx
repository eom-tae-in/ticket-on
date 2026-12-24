"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import { Ticket } from "lucide-react";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { ApiError } from "@/shared/api/ApiError";
import { QueryView } from "@/shared/layout/QueryView";
import { formatMonthDay } from "@/shared/lib/koreanTime";
import { formatWon } from "@/shared/lib/money";
import { useSubmit } from "@/shared/lib/useSubmit";
import { MY_TICKETS_HREF } from "@/shared/navigation/bookingPages";
import { CancellationChoiceRow } from "@/shared/ticket/CancellationChoiceRow";
import { RefundSummary } from "@/shared/ticket/RefundSummary";
import { useCancellationChoices, type CancellationChoice } from "@/shared/ticket/useCancellationChoices";
import { Banner } from "@/shared/ui/Banner";
import { Button, ButtonLink } from "@/shared/ui/Button";
import { Dialog } from "@/shared/ui/Dialog";
import { EmptyState } from "@/shared/ui/EmptyState";
import { FormError } from "@/shared/ui/FormError";
import { useToast } from "@/shared/ui/Toast";
import { TopAppBar } from "@/shared/ui/TopAppBar";
import { BOOKING_HISTORY_KEY, cancelTickets, getCancellationForm, type CancellationForm } from "./ticketApi";

/** 예매 취소 — 한 행사의 여러 예매 건에서 함께 골라 취소한다. 돌려받을 돈을 먼저 보인다 (docs/08 "취소") */
export function CancellationScreen({ publicAddress }: { publicAddress: string }) {
  const query = useQuery({ queryKey: ["cancellation", publicAddress], queryFn: () => getCancellationForm(publicAddress) });
  return (
    <main className="mx-auto flex min-h-dvh w-full max-w-[480px] flex-col bg-bg-surface">
      <TopAppBar title="예매 취소" backHref={MY_TICKETS_HREF} />
      <QueryView query={query}>
        {(form) =>
          form.bookings.length > 0 ? (
            <CancellationContent publicAddress={publicAddress} form={form} onOutdated={query.refetch} />
          ) : (
            <EmptyState
              icon={Ticket}
              title="취소할 수 있는 티켓이 없습니다"
              action={
                <ButtonLink href={MY_TICKETS_HREF} variant="secondary" size="medium">
                  내 티켓으로
                </ButtonLink>
              }
            />
          )
        }
      </QueryView>
    </main>
  );
}

type ContentProps = { publicAddress: string; form: CancellationForm; onOutdated: () => Promise<unknown> };

function CancellationContent({ publicAddress, form, onOutdated }: ContentProps) {
  const router = useRouter();
  const client = useQueryClient();
  const showToast = useToast();
  const [confirming, setConfirming] = useState(false);

  const choices = form.bookings.flatMap((booking) => booking.choices);
  const { countOf, setCount, chosenIn, chosen, returnAmount, requested } = useCancellationChoices(choices);
  const chosenBookings = form.bookings.filter((booking) => chosenIn(booking.choices).length > 0).length;

  const cancellation = useSubmit(async () => {
    setConfirming(false);
    try {
      await cancelTickets(publicAddress, requested, returnAmount);
    } catch (error) {
      if (error instanceof ApiError && error.status === 409) {
        // 그사이 금액이나 티켓이 바뀌었다. 바뀐 것을 보이고 다시 확인받는다
        await onOutdated();
      }
      throw error;
    }
    client.removeQueries({ queryKey: ["cancellation", publicAddress] });
    await client.invalidateQueries({ queryKey: BOOKING_HISTORY_KEY });
    showToast(`${chosen.length}장을 취소했습니다. ${formatWon(returnAmount)}을 돌려드립니다.`, "success");
    router.replace(MY_TICKETS_HREF);
  });

  return (
    <>
      <div className="flex flex-1 flex-col gap-lg px-lg pt-md pb-xl">
        <div className="flex flex-col gap-2xs">
          <p className="text-body-small text-text-secondary">{form.eventTitle}</p>
          <h2 className="text-heading-small text-text-primary">
            {choices.every((choice) => choice.byQuantity) ? "취소할 매수를 고르세요" : "취소할 좌석을 고르세요"}
          </h2>
        </div>
        {form.bookings.map((booking) => (
          <fieldset key={booking.bookingId} className="flex flex-col">
            <legend className="text-caption text-text-secondary">
              {[`${formatMonthDay(booking.bookedAt)} 예매 (${booking.bookingNumber})`, booking.bundleName].filter(Boolean).join(" · ")}
            </legend>
            {booking.choices.map((choice) => (
              <CancellationChoiceRow
                key={choice.ticketId}
                choice={choice}
                count={countOf(choice)}
                onChange={(count) => setCount(choice, count)}
              />
            ))}
            {changesIn(booking.choices).map((change) => (
              <Banner key={change} title={`출연자가 바뀌었습니다: ${change}`}>
                원하지 않으시면 공제 없이 취소하고 10%를 배상받을 수 있습니다.
              </Banner>
            ))}
            {booking.bundleName && <p className="text-caption text-text-secondary">묶음권은 묶은 날짜 전체를 함께 취소합니다.</p>}
          </fieldset>
        ))}
        {chosen.length > 0 && (
          <RefundSummary refunds={chosen} note={chosenBookings > 1 ? `${chosenBookings}건으로 나누어 처리` : undefined} />
        )}
        <p className="text-caption text-text-secondary">승인 없이 바로 환불됩니다. 카드 환불은 카드사 사정으로 며칠 걸릴 수 있습니다.</p>
      </div>
      <div className="sticky bottom-0 flex flex-col gap-xs border-t border-border-subtle bg-bg-surface px-lg pt-sm pb-xl">
        <FormError error={cancellation.formError} />
        <Button
          variant="danger"
          fullWidth
          disabled={chosen.length === 0}
          pending={cancellation.pending}
          onClick={() => setConfirming(true)}
        >
          {chosen.length === 0 ? "취소할 티켓을 골라 주세요" : `${chosen.length}장 취소 · ${formatWon(returnAmount)} 환불`}
        </Button>
      </div>
      <Dialog
        open={confirming}
        title={`${chosen.length}장을 취소하시겠습니까?`}
        onClose={() => setConfirming(false)}
        actions={
          <>
            <Button variant="secondary" size="medium" onClick={() => setConfirming(false)}>
              돌아가기
            </Button>
            <Button variant="danger" size="medium" onClick={() => cancellation.submit()}>
              환불받기
            </Button>
          </>
        }
      >
        {formatWon(returnAmount)}을 돌려드립니다. 좌석은 바로 풀려 되돌릴 수 없습니다.
      </Dialog>
    </>
  );
}

/** 이 예매에서 배상받을 수 있는 출연자 변경 — 알린 순서대로 */
function changesIn(choices: CancellationChoice[]): string[] {
  return [...new Set(choices.flatMap((choice) => choice.performerChanges))];
}
