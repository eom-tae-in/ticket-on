import type { Metadata } from "next";
import { AdminAccounts } from "@/features/admin-operations/AdminAccounts";

export const metadata: Metadata = { title: "관리자 계정" };

export default function AdminAccountsPage() {
  return <AdminAccounts />;
}
