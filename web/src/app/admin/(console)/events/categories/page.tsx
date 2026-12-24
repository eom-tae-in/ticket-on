import type { Metadata } from "next";
import { OtherCategories } from "@/features/admin-directory/OtherCategories";

export const metadata: Metadata = { title: "기타 카테고리" };

export default function OtherCategoriesPage() {
  return <OtherCategories />;
}
