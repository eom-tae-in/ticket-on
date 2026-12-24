/** 처리 화면의 종류 — 주소 /admin/tasks/{종류}/{번호}에 쓴다 */
export type TaskName =
  | "organizer-application"
  | "ownership-change"
  | "ownership-claim"
  | "organizer-name-change"
  | "organizer-change"
  | "qr-reissue"
  | "cancellation-inquiry"
  | "force-majeure"
  | "event-change"
  | "event-report"
  | "event-correction"
  | "organizer-information"
  | "receivable";
