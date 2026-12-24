"use client";

import { useState, type ReactNode } from "react";
import { changeNoticeQuestionOf, type ChangeNotice, type ChangeNoticeQuestion } from "./changeNotice";
import { ChangeNoticeDialog } from "./ChangeNoticeDialog";

type Asking = { question: ChangeNoticeQuestion; answer: (notice: ChangeNotice) => void };

/**
 * 큰 변경이면 예매자에게 알릴지 물은 뒤 저장한다. 물어야 하는지는 서버가 정한다 — 먼저 그냥 보내 보고, 고르라고 하면 창을 띄워 답과 함께 다시 보낸다.
 */
export function useChangeNotice(): { saveWithNotice: <Saved>(send: (notice?: ChangeNotice) => Promise<Saved>) => Promise<Saved>; dialog: ReactNode } {
  const [asking, setAsking] = useState<Asking>();

  async function saveWithNotice<Saved>(send: (notice?: ChangeNotice) => Promise<Saved>): Promise<Saved> {
    try {
      return await send();
    } catch (caught) {
      const question = changeNoticeQuestionOf(caught);
      if (!question) {
        throw caught;
      }
      const notice = await new Promise<ChangeNotice>((answer) => setAsking({ question, answer }));
      setAsking(undefined);
      return send(notice);
    }
  }

  return { saveWithNotice, dialog: asking && <ChangeNoticeDialog question={asking.question} onAnswer={asking.answer} /> };
}
