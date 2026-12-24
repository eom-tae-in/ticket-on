import type { Metadata } from "next";
import { WithdrawalScreen } from "@/features/account/WithdrawalScreen";

export const metadata: Metadata = { title: "회원 탈퇴" };

export default function WithdrawalPage() {
  return <WithdrawalScreen />;
}
