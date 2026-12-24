import type { BadgeTone } from "@/shared/ui/Badge";
import type { OrganizerListItem } from "./directoryApi";
import { stageIndexOf } from "./suspensionStages";

/** 주최자의 상태 — 활동 중이어도 정지했으면 그 단계를 보인다 */
export function organizerStatusOf({ status, suspensionStage }: Pick<OrganizerListItem, "status" | "suspensionStage">): {
  name: string;
  tone: BadgeTone;
} {
  switch (status) {
    case "PERMANENTLY_SUSPENDED":
      return { name: "영구 정지", tone: "danger" };
    case "CLOSED":
      return { name: "닫힘", tone: "neutral" };
    case "UNDER_REVIEW":
      return { name: "심사 중", tone: "info" };
    case "ACTIVE":
      return suspensionStage
        ? { name: `정지 ${stageIndexOf(suspensionStage) + 1}단계`, tone: "warning" }
        : { name: "활동 중", tone: "success" };
  }
}
