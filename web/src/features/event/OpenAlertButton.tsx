"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Bell, BellRing } from "lucide-react";
import Link from "next/link";
import { NOTIFICATION_SETTINGS_HREF } from "@/shared/navigation/myPages";
import { Button } from "@/shared/ui/Button";
import { useToast } from "@/shared/ui/Toast";
import { cancelOpenAlert, findOpenAlert, requestOpenAlert } from "@/shared/event/openAlertApi";

/** 예매 오픈 알림 신청과 해제. 로그인하지 않았으면 누를 때 로그인 화면으로 간다 */
export function OpenAlertButton({ publicAddress }: { publicAddress: string }) {
  const showToast = useToast();
  const queryClient = useQueryClient();
  const queryKey = ["open-alert", publicAddress];
  const alert = useQuery({ queryKey, queryFn: () => findOpenAlert(publicAddress) });
  const requested = alert.data?.requested ?? false;

  const change = useMutation({
    mutationFn: async () => {
      if (requested) {
        await cancelOpenAlert(publicAddress);
        return { requested: false, receiving: true };
      }
      return requestOpenAlert(publicAddress);
    },
    onSuccess: (changed) => {
      queryClient.setQueryData(queryKey, changed);
      showToast(
        changed.requested ? "오픈 알림을 신청했습니다" : "오픈 알림을 해제했습니다",
        changed.requested && changed.receiving ? "success" : "default",
      );
    },
    onError: (error) => showToast(error.message, "error"),
  });

  return (
    <div className="flex min-w-0 flex-1 flex-col gap-xs">
      {requested && !alert.data?.receiving && (
        <p className="text-body-small text-text-secondary">
          알림 설정에서 예매 오픈 알림이 꺼져 있어, 켜기 전에는 알림이 가지 않습니다.{" "}
          <Link href={NOTIFICATION_SETTINGS_HREF} className="text-text-brand underline">
            알림 설정 열기
          </Link>
        </p>
      )}
      <Button
        fullWidth
        variant={requested ? "secondary" : "primary"}
        pending={alert.isPending || change.isPending}
        leadingIcon={requested ? <BellRing aria-hidden className="size-icon-md" /> : <Bell aria-hidden className="size-icon-md" />}
        onClick={() => change.mutate()}
      >
        {requested ? "오픈 알림 해제" : "오픈 알림 받기"}
      </Button>
    </div>
  );
}
