import type { BadgeTone } from "@/shared/ui/Badge";
import type { WorkItem, WorkKind } from "./adminReviewApi";
import type { TaskName } from "./taskNames";

type WorkGroup =
  "주최자 신청·변경" | "계좌·사업자 변경" | "예매 대신 취소" | "QR 재발행" | "신고·수정 요청" | "취소·변경" | "주최자 정보 제공" | "미수금";

/** 처리 목록의 종류마다 보이는 이름과 묶음(Figma "처리 목록"), 처리 화면 */
export const WORK_KINDS: Record<WorkKind, { name: string; tone: BadgeTone; group: WorkGroup; task: TaskName }> = {
  ORGANIZER_APPLICATION: { name: "주최자 신청", tone: "info", group: "주최자 신청·변경", task: "organizer-application" },
  ORGANIZER_REOPENING: { name: "다시 열기", tone: "info", group: "주최자 신청·변경", task: "organizer-application" },
  OWNERSHIP_CHANGE: { name: "소유자 변경", tone: "neutral", group: "주최자 신청·변경", task: "ownership-change" },
  OWNERSHIP_CLAIM: { name: "소유자 이전 신청", tone: "warning", group: "주최자 신청·변경", task: "ownership-claim" },
  ORGANIZER_NAME_CHANGE: { name: "주최자명 변경", tone: "neutral", group: "주최자 신청·변경", task: "organizer-name-change" },
  ORGANIZER_CHANGE_REQUEST: { name: "계좌·사업자 변경", tone: "neutral", group: "계좌·사업자 변경", task: "organizer-change" },
  QR_REISSUE: { name: "QR 재발행", tone: "warning", group: "QR 재발행", task: "qr-reissue" },
  CANCELLATION_INQUIRY: { name: "대신 취소", tone: "danger", group: "예매 대신 취소", task: "cancellation-inquiry" },
  FORCE_MAJEURE_REVIEW: { name: "불가항력 확인", tone: "warning", group: "취소·변경", task: "force-majeure" },
  EVENT_CHANGE_REQUEST: { name: "연기·장소 변경", tone: "info", group: "취소·변경", task: "event-change" },
  EVENT_REPORT: { name: "행사 신고", tone: "warning", group: "신고·수정 요청", task: "event-report" },
  EVENT_CORRECTION: { name: "수정 요청 확인", tone: "info", group: "신고·수정 요청", task: "event-correction" },
  ORGANIZER_INFORMATION_REQUEST: { name: "주최자 정보 제공", tone: "neutral", group: "주최자 정보 제공", task: "organizer-information" },
  RECEIVABLE_PAYMENT: { name: "미수금 납부 확인", tone: "danger", group: "미수금", task: "receivable" },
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
export const WORK_QUEUE = { name: "처리 목록", href: WORK_QUEUE_PAGE };
export const TASK_PAGE_PREFIX = "/admin/tasks/";

/** 처리 화면의 주소 */
export function taskPageOf({ kind, targetId }: Pick<WorkItem, "kind" | "targetId">): string {
  return `${TASK_PAGE_PREFIX}${WORK_KINDS[kind].task}/${targetId}`;
}
