import type { components } from "@/shared/api/schema";

type StaffRole = components["schemas"]["ParticipatedOrganizer"]["role"];

export const STAFF_ROLE_NAMES: Record<StaffRole, string> = { OWNER: "소유자", OPERATOR: "운영자" };
