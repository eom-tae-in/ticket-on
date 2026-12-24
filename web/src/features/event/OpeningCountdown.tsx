"use client";

import { useRouter } from "next/navigation";
import { useEffect, useEffectEvent, useState } from "react";

const SECOND = 1000;
const MINUTE = 60 * SECOND;
const HOUR = 60 * MINUTE;
const DAY = 24 * HOUR;

/**
 * 예매 오픈까지 남은 시간 — "2일 02:12:45 남았습니다". 휴대폰 시계가 틀려도 맞게, 서버가 준 지금 시각에서 센다.
 * 다 되면 화면을 새로 불러온다.
 */
export function OpeningCountdown({ serverTime, opensAt }: { serverTime: string; opensAt: string }) {
  const router = useRouter();
  const total = Date.parse(opensAt) - Date.parse(serverTime);
  const [elapsed, setElapsed] = useState(0);
  const left = Math.max(0, total - elapsed);
  const opened = left === 0;

  const refresh = useEffectEvent(() => router.refresh());
  useEffect(() => {
    if (opened) {
      // 서버의 시계가 막 넘어가는 순간일 수 있어 열릴 때까지 되풀이한다
      const timer = setInterval(refresh, SECOND);
      return () => clearInterval(timer);
    }
    const startedAt = Date.now();
    const timer = setInterval(() => setElapsed(Date.now() - startedAt), SECOND);
    return () => clearInterval(timer);
  }, [opened, total]);

  return <span role="timer">{opened ? "곧 예매가 열립니다" : `${formatLeft(left)} 남았습니다`}</span>;
}

function formatLeft(milliseconds: number): string {
  const days = Math.floor(milliseconds / DAY);
  const clock = [Math.floor((milliseconds % DAY) / HOUR), Math.floor((milliseconds % HOUR) / MINUTE), Math.floor((milliseconds % MINUTE) / SECOND)]
    .map((part) => String(part).padStart(2, "0"))
    .join(":");
  return days > 0 ? `${days}일 ${clock}` : clock;
}
