import { api, call } from "@/shared/api/client";
import type { components } from "@/shared/api/schema";

export type InboxItem = components["schemas"]["NotificationInboxItem"];
export type NotificationSettings = components["schemas"]["NotificationSettingsResponse"];
export type NotificationPreference = components["schemas"]["NotificationPreferenceItem"]["preference"];
export type MarketingConsent = components["schemas"]["MarketingConsentResponse"];

export const NOTIFICATION_SETTINGS_KEY = ["notification-settings"];

/** 알림함을 연다. 여는 순간 모두 읽은 것이 되어, 다음에 열면 새로 온 것으로 보이지 않는다 */
export async function openInbox(): Promise<InboxItem[]> {
  return (await call(api.GET("/api/audience/notification-inbox"))).notifications;
}

export function getNotificationSettings(): Promise<NotificationSettings> {
  return call(api.GET("/api/audience/notification-settings"));
}

export function changePreference(preference: NotificationPreference, receives: boolean): Promise<NotificationSettings> {
  return call(api.PUT("/api/audience/notification-settings/{preference}", { params: { path: { preference } }, body: { receives } }));
}

export function changeMarketingConsent(agreed: boolean): Promise<MarketingConsent> {
  return call(api.PUT("/api/audience/notification-settings/marketing", { body: { agreed } }));
}
