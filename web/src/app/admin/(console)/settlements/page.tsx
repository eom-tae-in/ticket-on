import type { Metadata } from "next";
import { SettlementList } from "@/features/admin-operations/SettlementList";

export const metadata: Metadata = { title: "정산 완료 처리" };

export default function SettlementListPage() {
  return <SettlementList />;
}
