import type { Metadata } from "next";
import { NotificationSettingsScreen } from "@/features/notification/NotificationSettingsScreen";

export const metadata: Metadata = { title: "알림 설정" };

export default function NotificationSettingsPage() {
  return <NotificationSettingsScreen />;
}
