"use client";

import { useQuery } from "@tanstack/react-query";
import { Mail } from "lucide-react";
import Link from "next/link";
import { ApiError } from "@/shared/api/ApiError";
import { QueryView } from "@/shared/layout/QueryView";
import { formatLongMonthDay } from "@/shared/lib/koreanTime";
import { Badge } from "@/shared/ui/Badge";
import { EmptyState } from "@/shared/ui/EmptyState";
import { unsubscribeMarketing } from "./accountApi";

/** 광고 메일의 수신 거부 링크를 연 화면. 로그인 없이 열리자마자 처리한다 (docs/12 "마케팅 발송") */
export function UnsubscribeMarketing({ unsubscribeKey }: { unsubscribeKey: string }) {
  // 같은 링크로 여러 번 보내도 처음 처리한 날을 답한다
  const unsubscription = useQuery({
    queryKey: ["marketing-unsubscription", unsubscribeKey],
    queryFn: () => unsubscribeMarketing(unsubscribeKey),
    staleTime: Infinity,
  });
  return (
    <main className="mx-auto flex min-h-dvh w-full max-w-[480px] flex-col bg-bg-surface">
      <header className="flex items-center justify-between px-lg py-md">
        <Link href="/" className="text-heading-medium text-text-brand">
          ticket-on
        </Link>
        <Badge>수신 거부</Badge>
      </header>
      <div className="my-auto">
        {/* 링크가 틀렸으면 다시 불러와도 같다 */}
        {unsubscription.error instanceof ApiError && unsubscription.error.status === 404 ? (
          <EmptyState headingLevel={1} icon={Mail} title={unsubscription.error.message} />
        ) : (
          <QueryView query={unsubscription}>
            {(withdrawnOn) => (
              <EmptyState
                headingLevel={1}
                icon={Mail}
                title="신규 행사 소식을 더 보내지 않습니다"
                description={`${formatLongMonthDay(withdrawnOn)}에 처리했습니다. 예매·취소 안내 같은 거래 알림은 그대로 받습니다.`}
              />
            )}
          </QueryView>
        )}
      </div>
    </main>
  );
}
