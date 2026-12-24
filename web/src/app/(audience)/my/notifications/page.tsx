import type { Metadata } from "next";
import { NotificationInbox } from "@/features/notification/NotificationInbox";

export const metadata: Metadata = { title: "알림" };

export default function NotificationsPage() {
  return <NotificationInbox />;
}
