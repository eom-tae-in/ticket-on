"use client";

import "./globals.css";
import PageError from "./error";

/** 모든 화면을 감싸는 틀(layout.tsx)까지 실패했을 때. 틀이 없으므로 html과 body를 스스로 그린다 */
export default function GlobalError(props: { error: Error; retry: () => void }) {
  return (
    <html lang="ko">
      <body className="font-sans">
        <title>ticket-on</title>
        <PageError {...props} />
      </body>
    </html>
  );
}
