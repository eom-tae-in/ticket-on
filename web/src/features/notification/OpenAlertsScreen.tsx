"use client";

import { useQuery } from "@tanstack/react-query";
import { CalendarClock } from "lucide-react";
import { useState } from "react";
import { cancelOpenAlert, getOpenAlerts, OPEN_ALERTS_KEY, requestOpenAlert } from "@/shared/event/openAlertApi";
import { ListPage, ListSection } from "@/shared/layout/ListPage";
import { QueryView } from "@/shared/layout/QueryView";
import { formatLongMonthDay, formatTime } from "@/shared/lib/koreanTime";
import { useAction } from "@/shared/lib/useAction";
import { MY_HREF, NOTIFICATION_SETTINGS_HREF } from "@/shared/navigation/myPages";
import { Banner } from "@/shared/ui/Banner";
import { ButtonLink } from "@/shared/ui/Button";
import { EmptyState } from "@/shared/ui/EmptyState";
import { ListRow } from "@/shared/ui/ListRow";
import { Switch } from "@/shared/ui/Switch";

/** 오픈 알림을 신청한 행사. 끈 줄은 화면을 떠날 때까지 남아 있어 잘못 껐으면 다시 켤 수 있다 */
export function OpenAlertsScreen() {
  // 끄면 서버의 목록에서 빠지므로, 보는 동안에는 다시 부르지 않는다
  const query = useQuery({ queryKey: OPEN_ALERTS_KEY, queryFn: getOpenAlerts, staleTime: Infinity, gcTime: 0 });
  const [turnedOff, setTurnedOff] = useState<ReadonlySet<string>>(new Set());
  const { run: change } = useAction(async (publicAddress: string, on: boolean) => {
    await (on ? requestOpenAlert(publicAddress) : cancelOpenAlert(publicAddress));
    setTurnedOff((previous) => {
      const next = new Set(previous);
      if (on) {
        next.delete(publicAddress);
      } else {
        next.add(publicAddress);
      }
      return next;
    });
  });

  return (
    <ListPage title="오픈 알림" backHref={MY_HREF}>
      <QueryView query={query}>
        {({ events, receiving }) =>
          events.length > 0 ? (
            <>
              {!receiving && (
                <div className="px-md pt-md">
                  <Banner
                    tone="warning"
                    title="예매 오픈 알림이 꺼져 있습니다"
                    action={
                      <ButtonLink href={NOTIFICATION_SETTINGS_HREF} variant="tertiary" size="medium">
                        알림 설정 열기
                      </ButtonLink>
                    }
                  >
                    켜기 전에는 아래 행사가 열려도 알림이 가지 않습니다.
                  </Banner>
                </div>
              )}
              <ListSection>
                {events.map(({ publicAddress, title, bookingOpensAt }) => (
                  <ListRow
                    key={publicAddress}
                    title={title}
                    caption={bookingOpensAt && `${formatLongMonthDay(bookingOpensAt)} ${formatTime(bookingOpensAt)} 예매 오픈`}
                    trailing={
                      <Switch
                        label={`${title} 오픈 알림`}
                        checked={!turnedOff.has(publicAddress)}
                        onCheckedChange={(on) => change(publicAddress, on)}
                      />
                    }
                  />
                ))}
              </ListSection>
            </>
          ) : (
            <div className="my-auto">
              <EmptyState
                icon={CalendarClock}
                title="오픈 알림을 신청한 행사가 없습니다"
                description="예매가 열리기 전인 행사에서 신청할 수 있습니다."
                action={
                  <ButtonLink href="/" variant="secondary" size="medium">
                    공연 둘러보기
                  </ButtonLink>
                }
              />
            </div>
          )
        }
      </QueryView>
    </ListPage>
  );
}
