"use client";

import { useQuery } from "@tanstack/react-query";
import { CircleAlert, Hourglass } from "lucide-react";
import { useRouter } from "next/navigation";
import { useEffect } from "react";
import { ApiError } from "@/shared/api/ApiError";
import { Loading } from "@/shared/layout/QueryView";
import { bookingCompleteHref, MY_TICKETS_HREF } from "@/shared/navigation/bookingPages";
import { Button, ButtonLink } from "@/shared/ui/Button";
import { EmptyState } from "@/shared/ui/EmptyState";
import { useToast } from "@/shared/ui/Toast";
import { TopAppBar } from "@/shared/ui/TopAppBar";
import { settlePayment } from "./paymentApi";
import { keepPaymentFailure } from "./paymentFailure";
import type { PaymentReturn } from "./paymentReturn";

/** 결과를 모르는 동안 이 간격으로 다시 묻는다. 다시 물어도 두 번 결제되지 않는다 */
const RECHECK_MILLISECONDS = 5000;

type PaymentReturnedProps = {
  /** 좌석을 다시 고르기 시작하는 주소 */
  reselectHref: string;
  returned: PaymentReturn;
  /** 결과를 뺀 결제 화면 주소 */
  paymentHref: string;
};

/** 결제창에서 돌아온 화면 — 승인을 요청하고, 결과에 따라 완료 화면(변경이면 내 티켓)이나 결제 화면으로 보낸다 */
export function PaymentReturned({ reselectHref, returned, paymentHref }: PaymentReturnedProps) {
  const router = useRouter();
  const showToast = useToast();
  const query = useQuery({
    queryKey: ["payment-outcome", returned.bookingNumber],
    queryFn: () => settlePayment(returned),
    staleTime: Infinity,
    refetchOnWindowFocus: false,
    refetchInterval: ({ state }) => (state.data?.status === "NEEDS_CONFIRMATION" ? RECHECK_MILLISECONDS : false),
  });
  const outcome = query.data;

  useEffect(() => {
    if (outcome?.status === "PAID" && outcome.change) {
      // 자리를 확정하지 못했으면 기존 티켓이 그대로라는 것을 이 화면에 남겨 알린다
      if (!outcome.refundedForError) {
        showToast("변경했습니다. 카드 내역에 환불과 결제가 각각 표시됩니다.", "success");
        router.replace(MY_TICKETS_HREF);
      }
    } else if (outcome?.status === "PAID") {
      router.replace(bookingCompleteHref(outcome.bookingId));
    } else if (outcome?.status === "AWAITING_PAYMENT") {
      router.replace(paymentHref);
    } else if (outcome?.status === "FAILED" && outcome.seatsHeld) {
      keepPaymentFailure(outcome.failureMessage ?? "");
      router.replace(paymentHref);
    }
  }, [outcome, router, paymentHref, showToast]);

  return (
    <main className="mx-auto flex min-h-dvh w-full max-w-[480px] flex-col bg-bg-surface">
      <TopAppBar title="결제" />
      <div className="my-auto">
        {outcome?.status === "NEEDS_CONFIRMATION" ? (
          <EmptyState
            icon={Hourglass}
            title="결제를 확인하고 있습니다"
            description={
              <>
                <p>응답이 늦어지고 있습니다. 다시 결제하지 마세요.</p>
                <p>결과를 이메일로 알려 드립니다.</p>
              </>
            }
            action={
              <ButtonLink href="/" variant="secondary" size="medium">
                홈으로
              </ButtonLink>
            }
          />
        ) : outcome?.status === "FAILED" && !outcome.seatsHeld ? (
          <EmptyState
            icon={CircleAlert}
            title="결제가 되지 않았습니다"
            description={`${outcome.failureMessage ?? ""} 좌석을 잡아 두는 시간도 끝났습니다. 좌석을 다시 골라 주세요.`}
            action={
              <ButtonLink href={reselectHref} replace variant="secondary" size="medium">
                좌석 다시 고르기
              </ButtonLink>
            }
          />
        ) : outcome?.change && outcome.refundedForError ? (
          <EmptyState
            icon={CircleAlert}
            title="변경되지 않았습니다"
            description="결제하는 사이 새 자리를 확정하지 못했습니다. 새로 결제한 금액은 전액 환불했고, 기존 티켓은 그대로 쓸 수 있습니다."
            action={
              <ButtonLink href={MY_TICKETS_HREF} replace variant="secondary" size="medium">
                내 티켓으로
              </ButtonLink>
            }
          />
        ) : query.isError ? (
          <EmptyState icon={CircleAlert} title={query.error.message} action={<AfterError error={query.error} query={query} paymentHref={paymentHref} />} />
        ) : (
          <>
            <Loading />
            <p className="text-center text-body-medium text-text-secondary">결제를 마무리하고 있습니다. 화면을 닫지 마세요.</p>
          </>
        )}
      </div>
    </main>
  );
}

type AfterErrorProps = { error: Error; query: { isFetching: boolean; refetch: () => unknown }; paymentHref: string };

/** 서버가 까닭을 답했으면 결제 화면으로 돌아가고, 답을 듣지 못했으면 같은 결제를 다시 묻는다 */
function AfterError({ error, query, paymentHref }: AfterErrorProps) {
  if (error instanceof ApiError && error.status >= 400 && error.status < 500) {
    return (
      <ButtonLink href={paymentHref} replace variant="secondary" size="medium">
        결제 화면으로
      </ButtonLink>
    );
  }
  return (
    <Button variant="secondary" size="medium" pending={query.isFetching} onClick={() => query.refetch()}>
      결제 결과 다시 확인
    </Button>
  );
}
