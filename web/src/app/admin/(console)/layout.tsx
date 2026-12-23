import type { ReactNode } from "react";
import { AdminShell } from "@/features/admin-review/AdminShell";

/** 로그인한 관리자의 화면 — 왼쪽 메뉴가 있다 */
export default function AdminConsoleLayout({ children }: { children: ReactNode }) {
  return <AdminShell>{children}</AdminShell>;
}
