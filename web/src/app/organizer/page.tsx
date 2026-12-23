import type { Metadata } from "next";
import { OrganizerHome } from "@/features/organizer/OrganizerHome";

export const metadata: Metadata = { title: "주최 관리" };

export default function OrganizerPage() {
  return <OrganizerHome />;
}
