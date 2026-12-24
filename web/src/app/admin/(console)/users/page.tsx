import type { Metadata } from "next";
import { UserSearch } from "@/features/admin-directory/UserSearch";

export const metadata: Metadata = { title: "사용자 찾기" };

export default function UserSearchPage() {
  return <UserSearch />;
}
