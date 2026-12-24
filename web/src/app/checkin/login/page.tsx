import type { Metadata } from "next";
import { CheckinLogin } from "@/features/checkin/CheckinLogin";

export const metadata: Metadata = { title: "검표 로그인" };

export default function CheckinLoginPage() {
  return <CheckinLogin />;
}
