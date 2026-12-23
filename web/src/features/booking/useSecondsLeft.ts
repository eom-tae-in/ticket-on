"use client";

import { useEffect, useState } from "react";

const TICK_MILLISECONDS = 250;

/**
 * 서버가 알려 준 남은 시간을 1초씩 줄인다. 화면이 잠들었다 깨어나도 지난 시간만큼 줄어 있다.
 *
 * @param secondsLeft 서버가 답한 남은 시간. 아직 모르면 undefined
 * @param receivedAt  그 답을 받은 시각(Date.now)
 */
export function useSecondsLeft(secondsLeft: number | undefined, receivedAt: number): number | undefined {
  const [now, setNow] = useState(receivedAt);

  useEffect(() => {
    const timer = setInterval(() => setNow(Date.now()), TICK_MILLISECONDS);
    return () => clearInterval(timer);
  }, []);

  return secondsLeft === undefined ? undefined : Math.max(0, secondsLeft - Math.floor(Math.max(0, now - receivedAt) / 1000));
}
