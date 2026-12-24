import { cache } from "react";
import { ApiError } from "@/shared/api/ApiError";
import { call } from "@/shared/api/client";
import type { components } from "@/shared/api/schema";
import { serverApi } from "@/shared/api/serverApi";

export type OrganizerPageContent = components["schemas"]["OrganizerPageResponse"];
export type StaffProfile = components["schemas"]["StaffPublicProfileResponse"];

/** 주최자 페이지를 서버에서 부른다. 공개되지 않는 주최자면 undefined */
export const loadOrganizerPage = cache(async (organizerId: string): Promise<OrganizerPageContent | undefined> => {
  const api = await serverApi();
  return foundOrUndefined(organizerId, (id) =>
    call(api.GET("/api/public/organizers/{organizerId}", { params: { path: { organizerId: id } } }), { loginOptional: true }),
  );
});

/** 운영진 프로필을 서버에서 부른다. 없으면 undefined */
export const loadStaffProfile = cache(async (staffAccountId: string): Promise<StaffProfile | undefined> => {
  const api = await serverApi();
  return foundOrUndefined(staffAccountId, (id) =>
    call(api.GET("/api/public/staff-profiles/{staffAccountId}", { params: { path: { staffAccountId: id } } }), { loginOptional: true }),
  );
});

async function foundOrUndefined<T>(idText: string, load: (id: number) => Promise<T>): Promise<T | undefined> {
  if (!/^\d{1,15}$/.test(idText)) {
    return undefined;
  }
  try {
    return await load(Number(idText));
  } catch (error) {
    if (error instanceof ApiError && error.status === 404) {
      return undefined;
    }
    throw error;
  }
}
