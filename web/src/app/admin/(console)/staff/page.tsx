import type { Metadata } from "next";
import { StaffSearch } from "@/features/admin-directory/StaffSearch";

export const metadata: Metadata = { title: "운영진 찾기" };

export default function StaffSearchPage() {
  return <StaffSearch />;
}
