import type { Metadata } from "next";
import { ApplicationForm } from "@/features/organizer/ApplicationForm";

export const metadata: Metadata = { title: "주최자 신청" };

export default function NewApplicationPage() {
  return <ApplicationForm />;
}
