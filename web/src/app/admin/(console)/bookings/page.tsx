import type { Metadata } from "next";
import { BookingSearch } from "@/features/admin-directory/BookingSearch";

export const metadata: Metadata = { title: "예매 찾기" };

export default function BookingSearchPage() {
  return <BookingSearch />;
}
