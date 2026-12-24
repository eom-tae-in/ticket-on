import type { Metadata } from "next";
import { BlockList } from "@/features/admin-operations/BlockList";

export const metadata: Metadata = { title: "차단 목록" };

export default function BlockListPage() {
  return <BlockList />;
}
