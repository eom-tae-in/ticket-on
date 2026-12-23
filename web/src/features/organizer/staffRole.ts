import type { Affiliation } from "./organizerApi";

export const STAFF_ROLE_NAMES: Record<Affiliation["role"], string> = { OWNER: "소유자", OPERATOR: "운영자" };
