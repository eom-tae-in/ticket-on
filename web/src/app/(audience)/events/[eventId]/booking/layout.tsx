import type { Metadata } from "next";
import { QueryProvider } from "@/shared/api/QueryProvider";

export const metadata: Metadata = { title: "예매", robots: { index: false } };

export default function BookingLayout({ children }: LayoutProps<"/events/[eventId]/booking">) {
  return <QueryProvider>{children}</QueryProvider>;
}
