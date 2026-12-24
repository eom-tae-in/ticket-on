"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { ListPage, ListSection } from "@/shared/layout/ListPage";
import { QueryView } from "@/shared/layout/QueryView";
import { formatFullDate, formatLongDate, koreanToday } from "@/shared/lib/koreanTime";
import { MY_HREF } from "@/shared/navigation/myPages";
import { ListRow } from "@/shared/ui/ListRow";
import { Switch } from "@/shared/ui/Switch";
import { useToast } from "@/shared/ui/Toast";
import {
  changeMarketingConsent,
  changePreference,
  getNotificationSettings,
  NOTIFICATION_SETTINGS_KEY,
  type MarketingConsent,
  type NotificationPreference,
  type NotificationSettings,
} from "./notificationApi";

const PREFERENCES: Record<NotificationPreference, { title: string; caption: string }> = {
  BOOKING_CONFIRMATION: { title: "예매·취소 확인", caption: "예매·변경·취소·환불이 끝나면" },
  DAY_BEFORE_REMINDER: { title: "공연 전날 안내", caption: "전날 낮 12시 문자 · QR 미리 저장 안내 포함" },
  BOOKING_OPEN: { title: "예매 오픈 알림", caption: "알림을 신청한 행사가 열릴 때" },
};
const MARKETING_TITLE = "신규 행사 소식";

/** 알림 설정. 끌 수 없는 알림은 여기에 두지 않는다(docs/12) */
export function NotificationSettingsScreen() {
  const query = useQuery({ queryKey: NOTIFICATION_SETTINGS_KEY, queryFn: getNotificationSettings });
  const preference = useSettingChange(
    ({ preference, receives }: { preference: NotificationPreference; receives: boolean }) => changePreference(preference, receives),
    (settings, { preference, receives }) => ({
      ...settings,
      preferences: settings.preferences.map((each) => (each.preference === preference ? { ...each, receives } : each)),
    }),
  );
  const marketing = useSettingChange(changeMarketingConsent, (settings, agreed) => ({
    ...settings,
    marketing: { ...settings.marketing, agreed },
  }));

  return (
    <ListPage title="알림 설정" backHref={MY_HREF}>
      <QueryView query={query}>
        {(settings) => (
          <>
            <ListSection title="거래 알림">
              {settings.preferences.map(({ preference: key, receives }) => (
                <ListRow
                  key={key}
                  {...PREFERENCES[key]}
                  trailing={
                    <Switch
                      label={PREFERENCES[key].title}
                      checked={receives}
                      onCheckedChange={(checked) => preference.mutate({ preference: key, receives: checked })}
                    />
                  }
                />
              ))}
            </ListSection>
            <ListSection title="마케팅 수신 (선택)" note={marketing.isPending ? undefined : consentNote(settings.marketing)}>
              <ListRow
                title={MARKETING_TITLE}
                caption="이메일로만 보냅니다"
                trailing={<Switch label={MARKETING_TITLE} checked={settings.marketing.agreed} onCheckedChange={marketing.mutate} />}
              />
            </ListSection>
          </>
        )}
      </QueryView>
    </ListPage>
  );
}

/** 누르면 바로 바꿔 보이고, 끝나면 서버의 값으로 맞춘다. 실패하면 까닭을 알리고 되돌아간다. 이어서 누른 것은 차례로 보낸다 */
function useSettingChange<Change>(
  change: (value: Change) => Promise<unknown>,
  apply: (settings: NotificationSettings, value: Change) => NotificationSettings,
) {
  const queryClient = useQueryClient();
  const showToast = useToast();
  return useMutation({
    scope: { id: NOTIFICATION_SETTINGS_KEY[0] },
    mutationFn: change,
    onMutate: async (value) => {
      await queryClient.cancelQueries({ queryKey: NOTIFICATION_SETTINGS_KEY });
      queryClient.setQueryData<NotificationSettings>(NOTIFICATION_SETTINGS_KEY, (settings) => settings && apply(settings, value));
    },
    onError: (error) => showToast(error.message, "error"),
    onSettled: () => queryClient.invalidateQueries({ queryKey: NOTIFICATION_SETTINGS_KEY }),
  });
}

function consentNote({ agreed, agreedAt, withdrawnAt }: MarketingConsent): string {
  if (agreed) {
    return agreedAt ? `${dayOf(agreedAt)} 동의 · 언제든 철회할 수 있습니다` : "언제든 철회할 수 있습니다";
  }
  return withdrawnAt ? `${dayOf(withdrawnAt)} 철회 · 다시 켜면 동의 일시가 새로 기록됩니다` : "켜면 동의 일시가 기록됩니다";
}

/** 3월 12일. 올해가 아니면 2025.3.12 */
function dayOf(text: string): string {
  return text.slice(0, 4) === koreanToday().slice(0, 4) ? formatLongDate(text) : formatFullDate(text);
}
