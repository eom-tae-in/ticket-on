import type { ReactNode } from "react";
import { QueryProvider } from "@/shared/api/QueryProvider";
import { SiteFooter } from "@/shared/layout/SiteFooter";

/** 주최 영역 공통 — 운영자 정보와 약관은 모든 페이지 하단에 둔다(docs/13) */
export default function OrganizerLayout({ children }: { children: ReactNode }) {
  return (
    <>
      <QueryProvider>{children}</QueryProvider>
      <SiteFooter />
    </>
  );
}
