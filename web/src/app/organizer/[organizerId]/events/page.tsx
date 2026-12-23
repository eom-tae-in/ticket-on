import type { Metadata } from "next";
import { PageHeader } from "@/shared/ui/PageHeader";

export const metadata: Metadata = { title: "내 행사" };

export default function EventsPage() {
  return <PageHeader title="내 행사" />;
}
