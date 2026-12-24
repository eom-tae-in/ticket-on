import { api, call } from "@/shared/api/client";
import type { components } from "@/shared/api/schema";

/** 내가 속한 주최자들과 받은 초대 */
export type OrganizerHome = components["schemas"]["OrganizerHomeResponse"];

export const ORGANIZER_HOME_KEY = ["organizer", "home"];

export function getOrganizerHome(): Promise<OrganizerHome> {
  return call(api.GET("/api/organizer/home"));
}
