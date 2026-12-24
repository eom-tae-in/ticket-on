"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useCallback, useEffect, useState } from "react";
import { ApiError, SERVER_FAILED_MESSAGE } from "@/shared/api/ApiError";
import { useToast } from "@/shared/ui/Toast";
import type { BookingTarget } from "./bookingTarget";
import { getSeatHold, startSeatHold, type SeatHold } from "./seatHoldApi";
import { useSecondsLeft } from "./useSecondsLeft";

/** 이 선점으로는 더 할 수 없다는 답. 처음부터 다시 골라야 한다 */
const LOST_CODES = ["SEAT_HOLD_EXPIRED", "SEAT_HOLD_REPLACED", "SEAT_HOLD_NOT_FOUND"];
const RECHECK_MILLISECONDS = 1000;

type Change = {
  send: (holdId: number) => Promise<SeatHold>;
  onError?: (error: unknown) => void;
  onSettled?: () => void;
};

/**
 * 자리 잡기(선점) — 화면에 들어온 순간 시작하고, 고른 것과 남은 시간을 서버의 답으로 맞춘다.
 *
 * 바꾸는 요청은 누른 차례대로 하나씩 보낸다. 여럿을 한꺼번에 보내면 늦게 온 옛 답이 새 답을 덮는다.
 */
export function useSeatHold(target: BookingTarget) {
  const client = useQueryClient();
  const showToast = useToast();
  const [lostMessage, setLostMessage] = useState<string>();
  const queryKey = ["seat-hold", target];

  const query = useQuery({
    queryKey,
    queryFn: () => startSeatHold(target),
    staleTime: Infinity,
    gcTime: 0,
  });
  const secondsLeft = useSecondsLeft(query.data?.secondsLeft, query.dataUpdatedAt);

  /** 선점을 잃었다는 답이면 알리고 true */
  const noticeLoss = useCallback((error: unknown): boolean => {
    const lost = error instanceof ApiError && LOST_CODES.includes(error.code);
    if (lost) {
      setLostMessage(error.message);
    }
    return lost;
  }, []);

  const mutation = useMutation({
    scope: { id: "seat-hold" },
    mutationFn: ({ send }: Change) => send(client.getQueryData<SeatHold>(queryKey)!.holdId),
    onSuccess: (hold) => client.setQueryData(queryKey, hold),
    onError: (error, { onError }) => {
      onError?.(error);
      if (!noticeLoss(error)) {
        showToast(error instanceof ApiError ? error.message : SERVER_FAILED_MESSAGE, "error");
      }
    },
    onSettled: (_data, _error, { onSettled }) => onSettled?.(),
  });

  // 시간이 다 되면 정말 끝났는지 서버에 묻는다. 화면의 시계가 조금 빠를 수 있다
  const holdId = query.data?.holdId;
  const timeOver = secondsLeft === 0 && !lostMessage;
  useEffect(() => {
    if (!timeOver || holdId === undefined) {
      return;
    }
    const check = () =>
      getSeatHold(holdId).then(
        (hold) => hold.secondsLeft > 0 && client.setQueryData(["seat-hold", target], hold),
        (error) => noticeLoss(error),
      );
    check();
    const timer = setInterval(check, RECHECK_MILLISECONDS);
    return () => clearInterval(timer);
  }, [timeOver, holdId, client, target, noticeLoss]);

  async function restart() {
    await query.refetch();
    setLostMessage(undefined);
  }

  return { query, hold: query.data, secondsLeft: lostMessage ? 0 : secondsLeft, lostMessage, noticeLoss, restart, change: mutation.mutate };
}
