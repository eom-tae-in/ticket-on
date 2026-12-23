import type { Metadata } from "next";
import { WorkQueue } from "@/features/admin-review/WorkQueue";

export const metadata: Metadata = { title: "처리 목록" };

export default function AdminPage() {
  return <WorkQueue />;
}
