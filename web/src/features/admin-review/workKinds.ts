import type { BadgeTone } from "@/shared/ui/Badge";
import type { WorkItem, WorkKind } from "./adminReviewApi";

type WorkGroup =
  | "주최자 신청·변경"
  | "계좌·사업자 변경"
  | "예매 대신 취소"
  | "QR 재발행"
  | "신고·수정 요청"
  | "취소·변경"
  | "주최자 정보 제공"
  | "미수금";

/** 처리 목록의 종류마다 보이는 이름과 묶음(Figma "처리 목록") */
export const WORK_KINDS: Record<WorkKind, { name: string; tone: BadgeTone; group: WorkGroup }> = {
  ORGANIZER_APPLICATION: { name: "주최자 신청", tone: "info", group: "주최자 신청·변경" },
  ORGANIZER_REOPENING: { name: "다시 열기", tone: "info", group: "주최자 신청·변경" },
  OWNERSHIP_CHANGE: { name: "소유자 변경", tone: "neutral", group: "주최자 신청·변경" },
  OWNERSHIP_CLAIM: { name: "소유자 이전 신청", tone: "warning", group: "주최자 신청·변경" },
  ORGANIZER_NAME_CHANGE: { name: "주최자명 변경", tone: "neutral", group: "주최자 신청·변경" },
  ORGANIZER_CHANGE_REQUEST: { name: "계좌·사업자 변경", tone: "neutral", group: "계좌·사업자 변경" },
  QR_REISSUE: { name: "QR 재발행", tone: "warning", group: "QR 재발행" },
  CANCELLATION_INQUIRY: { name: "대신 취소", tone: "danger", group: "예매 대신 취소" },
  FORCE_MAJEURE_REVIEW: { name: "불가항력 확인", tone: "warning", group: "취소·변경" },
  EVENT_CHANGE_REQUEST: { name: "연기·장소 변경", tone: "info", group: "취소·변경" },
  EVENT_REPORT: { name: "행사 신고", tone: "warning", group: "신고·수정 요청" },
  EVENT_CORRECTION: { name: "수정 요청 확인", tone: "info", group: "신고·수정 요청" },
  ORGANIZER_INFORMATION_REQUEST: { name: "주최자 정보 제공", tone: "neutral", group: "주최자 정보 제공" },
  RECEIVABLE_PAYMENT: { name: "미수금 납부 확인", tone: "danger", group: "미수금" },
};

export const WORK_GROUPS: readonly WorkGroup[] = [
  "주최자 신청·변경",
  "계좌·사업자 변경",
  "예매 대신 취소",
  "QR 재발행",
  "신고·수정 요청",
  "취소·변경",
  "주최자 정보 제공",
  "미수금",
];

export const WORK_QUEUE_PAGE = "/admin";
export const TASK_PAGE_PREFIX = "/admin/tasks/";
export const ORGANIZER_APPLICATION_TASK = "organizer-application";
export const QR_REISSUE_TASK = "qr-reissue";
export const FORCE_MAJEURE_TASK = "force-majeure";
export const EVENT_CHANGE_TASK = "event-change";

const TASKS: Partial<Record<WorkKind, string>> = {
  ORGANIZER_APPLICATION: ORGANIZER_APPLICATION_TASK,
  ORGANIZER_REOPENING: ORGANIZER_APPLICATION_TASK,
  QR_REISSUE: QR_REISSUE_TASK,
  FORCE_MAJEURE_REVIEW: FORCE_MAJEURE_TASK,
  EVENT_CHANGE_REQUEST: EVENT_CHANGE_TASK,
};

/** 처리 화면의 주소. 아직 처리 화면이 없는 종류는 없다 */
export function taskPageOf({ kind, targetId }: WorkItem): string | undefined {
  const task = TASKS[kind];
  return task && `${TASK_PAGE_PREFIX}${task}/${targetId}`;
}
