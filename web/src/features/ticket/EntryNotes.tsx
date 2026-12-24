import { Check } from "lucide-react";
import { classNames } from "@/shared/lib/classNames";
import { sessionNotes, type EntrySession } from "@/shared/ticket/ticketSessions";

/** 티켓에 덧붙는 한 줄들 — 하루짜리는 "입장 완료", 묶음권은 날마다 입장했는지와 못 가는 날 */
export function EntryNotes({ sessions }: { sessions: readonly EntrySession[] }) {
  if (sessions.length === 1) {
    return sessions[0].entered && <Note entered>입장 완료</Note>;
  }
  return sessionNotes(sessions).map(({ key, text, entered }) => (
    <Note key={key} entered={entered}>
      {text}
    </Note>
  ));
}

function Note({ entered, children }: { entered: boolean; children: string }) {
  return (
    <p className={classNames("flex items-center gap-2xs text-body-small", entered ? "text-text-success" : "text-text-secondary")}>
      {entered && <Check aria-hidden className="size-icon-sm shrink-0" />}
      {children}
    </p>
  );
}
