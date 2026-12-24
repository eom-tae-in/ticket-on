"use client";

import { useQuery } from "@tanstack/react-query";
import { CalendarClock, Settings, UserRound } from "lucide-react";
import { getOpenAlerts, OPEN_ALERTS_KEY } from "@/shared/event/openAlertApi";
import { QueryView } from "@/shared/layout/QueryView";
import { TabPage } from "@/shared/layout/TabPage";
import { useAction } from "@/shared/lib/useAction";
import { leaveTo } from "@/shared/navigation/leaveTo";
import { MY_ACCOUNT_HREF, MY_OPEN_ALERTS_HREF, NOTIFICATION_SETTINGS_HREF, WITHDRAWAL_HREF } from "@/shared/navigation/myPages";
import { Banner } from "@/shared/ui/Banner";
import { Button, ButtonLink } from "@/shared/ui/Button";
import { LinkRow } from "@/shared/ui/LinkRow";
import { PROVIDER_NAMES } from "./accountPages";
import { getMyAccount, logOut, MY_ACCOUNT_KEY } from "./myAccountApi";

/** 마이 — 내 계정과 설정으로 가는 목록 */
export function MyHome() {
  const account = useQuery({ queryKey: MY_ACCOUNT_KEY, queryFn: getMyAccount });
  const openAlerts = useQuery({ queryKey: OPEN_ALERTS_KEY, queryFn: getOpenAlerts });
  const { run: leave, pending } = useAction(async () => {
    await logOut();
    await leaveTo("/");
  });

  return (
    <TabPage title="마이">
      <QueryView query={account}>
        {({ name, email, suspended, linkedOAuthProviders }) => (
          <>
            <div className="flex flex-col gap-2xs bg-bg-surface px-lg pt-xs pb-md">
              <p className="text-heading-small text-text-primary">{name}</p>
              <p className="text-body-small break-words text-text-secondary">
                {[email, ...linkedOAuthProviders.map((provider) => `${PROVIDER_NAMES[provider]} 연결됨`)].join(" · ")}
              </p>
              {suspended && (
                <div className="mt-sm">
                  <Banner tone="danger" title="이용이 정지된 계정입니다">
                    새로 예매하거나 좌석과 전화번호를 바꿀 수 없습니다. 이미 산 티켓은 그대로 쓰고 취소할 수 있습니다.
                  </Banner>
                </div>
              )}
            </div>
            <nav aria-label="내 계정" className="mt-xs bg-bg-surface px-md py-xs">
              <LinkRow icon={Settings} href={NOTIFICATION_SETTINGS_HREF} title="알림 설정" caption="예매·취소 확인, 공연 전날 안내, 오픈 알림" />
              <LinkRow
                icon={CalendarClock}
                href={MY_OPEN_ALERTS_HREF}
                title="오픈 알림 신청한 행사"
                caption={openAlerts.data && `${openAlerts.data.events.length}개`}
              />
              <LinkRow icon={UserRound} href={MY_ACCOUNT_HREF} title="계정 정보" caption="휴대폰 번호 · 비밀번호 · 간편 로그인 연결" />
            </nav>
            <div className="flex flex-col items-start px-sm py-md">
              <Button variant="tertiary" size="medium" pending={pending} onClick={leave}>
                로그아웃
              </Button>
              <ButtonLink href={WITHDRAWAL_HREF} variant="tertiary" size="medium">
                회원 탈퇴
              </ButtonLink>
            </div>
          </>
        )}
      </QueryView>
    </TabPage>
  );
}
