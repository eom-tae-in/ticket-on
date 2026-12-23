import type { ReactNode } from "react";
import { SiteFooter } from "@/shared/layout/SiteFooter";

/** 검표 영역 공통 — 운영자 정보와 약관은 모든 페이지 하단에 둔다(docs/13) */
export default function CheckinLayout({ children }: { children: ReactNode }) {
  return (
    <>
      {children}
      <SiteFooter />
    </>
  );
}
