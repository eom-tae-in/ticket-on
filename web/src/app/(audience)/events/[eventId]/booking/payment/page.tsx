import { CreditCard } from "lucide-react";
import { EmptyState } from "@/shared/ui/EmptyState";

/** 결제 — 화면은 결제를 만들 때 채운다(#142) */
export default function PaymentPage() {
  return (
    <main className="mx-auto flex min-h-dvh w-full max-w-[480px] flex-col justify-center bg-bg-surface">
      <EmptyState icon={CreditCard} title="결제 화면을 준비하고 있습니다" description="고른 자리는 남은 시간 동안 그대로 잡혀 있습니다." />
    </main>
  );
}
