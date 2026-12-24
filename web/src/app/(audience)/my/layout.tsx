import type { Metadata } from "next";
import { QueryProvider } from "@/shared/api/QueryProvider";

export const metadata: Metadata = { title: "마이", robots: { index: false } };

export default function MyLayout({ children }: LayoutProps<"/my">) {
  return <QueryProvider>{children}</QueryProvider>;
}
