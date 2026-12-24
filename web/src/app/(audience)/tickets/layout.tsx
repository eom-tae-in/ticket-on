import type { Metadata } from "next";
import { QueryProvider } from "@/shared/api/QueryProvider";

export const metadata: Metadata = { title: "내 티켓", robots: { index: false } };

export default function TicketsLayout({ children }: LayoutProps<"/tickets">) {
  return <QueryProvider>{children}</QueryProvider>;
}
