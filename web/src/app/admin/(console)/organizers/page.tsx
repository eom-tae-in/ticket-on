import type { Metadata } from "next";
import { OrganizerList } from "@/features/admin-directory/OrganizerList";

export const metadata: Metadata = { title: "주최자" };

export default function OrganizerListPage() {
  return <OrganizerList />;
}
