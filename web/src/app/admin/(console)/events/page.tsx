import type { Metadata } from "next";
import { EventDirectory } from "@/features/admin-directory/EventDirectory";

export const metadata: Metadata = { title: "행사" };

export default function EventDirectoryPage() {
  return <EventDirectory />;
}
