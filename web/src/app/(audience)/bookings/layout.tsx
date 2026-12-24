import type { Metadata } from "next";
import { QueryProvider } from "@/shared/api/QueryProvider";

export const metadata: Metadata = { title: "예매", robots: { index: false } };

export default function BookingsLayout({ children }: LayoutProps<"/bookings">) {
  return <QueryProvider>{children}</QueryProvider>;
}
