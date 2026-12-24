"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import { Copy, ExternalLink } from "lucide-react";
import { useState } from "react";
import { eventPartKey, type EventPath } from "@/shared/event/organizerEventApi";
import { QueryView } from "@/shared/layout/QueryView";
import { useAction } from "@/shared/lib/useAction";
import { CHECKIN_LOGIN_PAGE } from "@/shared/navigation/checkinPages";
import { Banner } from "@/shared/ui/Banner";
import { Button } from "@/shared/ui/Button";
import { Dialog } from "@/shared/ui/Dialog";
import { TextField } from "@/shared/ui/TextField";
import { useToast } from "@/shared/ui/Toast";
import {
  getCheckinAccount,
  issueCheckinAccount,
  reissueCheckinPassword,
  type CheckinAccount,
  type IssuedCheckinAccount,
} from "./checkinSetupApi";
import { useOpenCheckin } from "./useOpenCheckin";

/** 행사마다 하나인 검표 계정 — 만들기, 비밀번호 재발급, 검표 화면 열기 */
export function CheckinAccountPanel({ event }: { event: EventPath }) {
  const account = useQuery({ queryKey: eventPartKey(event, "checkin-account"), queryFn: () => getCheckinAccount(event) });
  return <QueryView query={account}>{(data) => <LoadedPanel event={event} account={data} />}</QueryView>;
}

function LoadedPanel({ event, account }: { event: EventPath; account: CheckinAccount }) {
  const queryClient = useQueryClient();
  const showToast = useToast();
  // 비밀번호는 만들거나 재발급한 때만 받는다. 이 화면을 떠나면 다시 볼 수 없다
  const [issued, setIssued] = useState<IssuedCheckinAccount>();
  const [askingToReissue, setAskingToReissue] = useState(false);
  const openCheckin = useOpenCheckin(event);

  const issue = useAction(async () => {
    setIssued(await issueCheckinAccount(event));
    await queryClient.invalidateQueries({ queryKey: eventPartKey(event, "checkin-account") });
  });
  const reissue = useAction(async () => {
    setIssued(await reissueCheckinPassword(event));
    setAskingToReissue(false);
  });
  const copy = async ({ loginId, password }: IssuedCheckinAccount) => {
    try {
      await navigator.clipboard.writeText(
        [`검표 화면: ${window.location.origin}${CHECKIN_LOGIN_PAGE}`, `아이디: ${loginId}`, `비밀번호: ${password}`].join("\n"),
      );
      showToast("검표 계정을 복사했습니다", "success");
    } catch {
      showToast("복사하지 못했습니다. 직접 적어 주세요.", "error");
    }
  };

  const loginId = issued?.loginId ?? account.loginId;
  if (!loginId) {
    return (
      <div className="flex flex-col items-start gap-sm">
        <p className="text-body-small text-text-secondary">아직 검표 계정이 없습니다. 만들면 아이디와 비밀번호를 한 번 보여 드립니다.</p>
        <Button variant="secondary" size="medium" pending={issue.pending} onClick={() => issue.run()}>
          검표 계정 만들기
        </Button>
      </div>
    );
  }
  return (
    <div className="flex flex-col gap-md">
      <div className="grid gap-md sm:grid-cols-2">
        <TextField size="medium" label="아이디" value={loginId} disabled readOnly />
        {issued ? (
          <TextField size="medium" label="비밀번호" value={issued.password} readOnly />
        ) : (
          <TextField size="medium" label="비밀번호" type="password" value="password" disabled readOnly autoComplete="off" />
        )}
      </div>
      {issued && (
        <Banner
          tone="warning"
          title="비밀번호는 지금만 보입니다"
          action={
            <Button variant="tertiary" size="medium" leadingIcon={<Copy aria-hidden className="size-icon-md" />} onClick={() => copy(issued)}>
              검표하는 사람에게 보낼 글 복사
            </Button>
          }
        >
          이 화면을 떠나면 다시 볼 수 없습니다. 잊으면 재발급하세요.
        </Banner>
      )}
      <div className="flex flex-wrap gap-xs">
        <Button variant="secondary" size="medium" onClick={() => setAskingToReissue(true)}>
          비밀번호 재발급
        </Button>
        <Button
          variant="tertiary"
          size="medium"
          pending={openCheckin.pending}
          trailingIcon={<ExternalLink aria-hidden className="size-icon-md" />}
          onClick={() => openCheckin.run()}
        >
          검표 화면 열기
        </Button>
      </div>
      <p className="text-caption text-text-secondary">재발급하면 로그인된 기기가 모두 끊깁니다. 공연 당일이면 한 번 더 확인합니다.</p>
      <Dialog
        open={askingToReissue}
        title="비밀번호를 재발급할까요?"
        onClose={() => setAskingToReissue(false)}
        actions={
          <>
            <Button variant="secondary" size="medium" onClick={() => setAskingToReissue(false)}>
              닫기
            </Button>
            <Button variant="danger" size="medium" pending={reissue.pending} onClick={() => reissue.run()}>
              재발급
            </Button>
          </>
        }
      >
        {account.sessionToday
          ? "오늘 공연이 있습니다. 재발급하면 입구에서 쓰는 기기가 모두 로그아웃됩니다."
          : "재발급하면 이 계정으로 로그인한 기기가 모두 로그아웃됩니다."}
      </Dialog>
    </div>
  );
}
