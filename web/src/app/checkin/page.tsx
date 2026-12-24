import type { Metadata } from "next";
import { ScanDesk } from "@/features/checkin/ScanDesk";

export const metadata: Metadata = { title: "검표" };

export default function CheckinPage() {
  return <ScanDesk />;
}
