"use client";

import { useQuery } from "@tanstack/react-query";
import { RefreshCw, Wallet } from "lucide-react";
import { QueryView } from "@/shared/layout/QueryView";
import { formatMonthDay } from "@/shared/lib/koreanTime";
import { formatWon } from "@/shared/lib/money";
import { MY_TICKETS_HREF } from "@/shared/navigation/bookingPages";
import { Banner } from "@/shared/ui/Banner";
import { SummaryRow } from "@/shared/ui/SummaryRow";
import { TopAppBar } from "@/shared/ui/TopAppBar";
import { getPaymentHistory } from "./ticketApi";

/** 결제·환불 내역 — 예매 건 하나에서 돈이 움직인 줄 */
export function PaymentHistoryScreen({ bookingId }: { bookingId: number }) {
  const query = useQuery({ queryKey: ["payment-history", bookingId], queryFn: () => getPaymentHistory(bookingId) });
  return (
    <main className="mx-auto flex min-h-dvh w-full max-w-[480px] flex-col bg-bg-surface">
      <TopAppBar title="결제·환불 내역" backHref={MY_TICKETS_HREF} />
      <QueryView query={query}>
        {(history) => (
          <div className="flex flex-col gap-md px-lg pt-xs pb-xl">
            <div>
              <p className="text-body-small text-text-secondary">
                예매번호 <span className="font-mono text-code-small">{history.bookingNumber}</span>
              </p>
              <h2 className="text-heading-small text-text-primary">{history.eventTitle}</h2>
            </div>
            <ul className="flex flex-col">
              {history.entries.map((entry, index) => {
                const Icon = entry.kind === "PAYMENT" ? Wallet : RefreshCw;
                return (
                  <li key={index} className="flex items-center gap-sm py-sm">
                    <Icon aria-hidden className="size-icon-lg shrink-0 text-icon-secondary" />
                    <div className="min-w-0 flex-1">
                      <p className="text-body-large text-text-primary">{entry.label}</p>
                      <p className="text-caption text-text-secondary">
                        {formatMonthDay(entry.occurredAt)} · {entry.description}
                      </p>
                    </div>
                    <p className="shrink-0 text-body-medium text-text-secondary">
                      {entry.returned && "−"}
                      {formatWon(entry.amount)}
                    </p>
                  </li>
                );
              })}
            </ul>
            {history.heldCompensation > 0 && (
              <Banner title={`배상 ${formatWon(history.heldCompensation)}을 확인하고 있습니다`}>
                주최자가 불가항력으로 취소했다고 알려 와 관리자가 확인합니다. 결과는 이메일로 알려드립니다.
              </Banner>
            )}
            <dl className="flex flex-col gap-xs rounded-lg bg-bg-subtle p-md">
              <SummaryRow label="적용된 할인" wrap>
                {history.discountSummary}
              </SummaryRow>
              <div className="flex items-center justify-between border-t border-border-default pt-sm">
                <dt className="text-heading-small text-text-primary">실 결제액</dt>
                <dd className="text-heading-medium text-text-primary">{formatWon(history.netPaidAmount)}</dd>
              </div>
            </dl>
            <p className="text-caption text-text-secondary">세금계산서·현금영수증은 발급하지 않습니다.</p>
          </div>
        )}
      </QueryView>
    </main>
  );
}
