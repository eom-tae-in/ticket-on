import type { Metadata } from "next";
// 글꼴 파일을 화면과 함께 배포한다(IBM Plex Sans KR · Mono). 글자 범위별로 나뉘어 있어 화면에 나온 글자만 내려받는다
import "@fontsource/ibm-plex-sans-kr/400.css";
import "@fontsource/ibm-plex-sans-kr/500.css";
import "@fontsource/ibm-plex-sans-kr/600.css";
import "@fontsource/ibm-plex-sans-kr/700.css";
import "@fontsource/ibm-plex-mono/400.css";
import "@fontsource/ibm-plex-mono/500.css";
import { ToastProvider } from "@/shared/ui/Toast";
import "./globals.css";

export const metadata: Metadata = {
  title: { default: "ticket-on", template: "%s · ticket-on" },
  description: "소규모 주최자가 좌석 배치도를 직접 만들고, 관객이 원하는 자리를 골라 예매하는 서비스",
};

export default function RootLayout({
  children,
}: Readonly<{
  children: React.ReactNode;
}>) {
  return (
    <html lang="ko">
      <body className="font-sans">
        <ToastProvider>{children}</ToastProvider>
      </body>
    </html>
  );
}
