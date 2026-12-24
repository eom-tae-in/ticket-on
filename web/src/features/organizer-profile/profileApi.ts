import { api, call } from "@/shared/api/client";
import type { components } from "@/shared/api/schema";
import type { Participation } from "@/shared/organizer/participation";
import type { MyProfile } from "@/shared/organizer/myProfileApi";

type Schemas = components["schemas"];

export type OrganizerPublicProfile = Schemas["OrganizerPublicProfileResponse"];

export function publicProfileKey(organizerId: number) {
  return ["organizer", "public-profile", organizerId];
}

export function getPublicProfile(organizerId: number): Promise<OrganizerPublicProfile> {
  return call(api.GET("/api/organizer/organizers/{organizerId}/public-profile", { params: { path: { organizerId } } }));
}

export function changePublicProfile(organizerId: number, body: Schemas["ChangeOrganizerPublicProfileRequest"]): Promise<OrganizerPublicProfile> {
  return call(api.PUT("/api/organizer/organizers/{organizerId}/public-profile", { params: { path: { organizerId } }, body }));
}

export function uploadLogo(organizerId: number, logo: Blob): Promise<OrganizerPublicProfile> {
  const form = new FormData();
  form.append("logo", logo, "logo.jpg");
  return call(
    api.POST("/api/organizer/organizers/{organizerId}/public-profile/logo", {
      params: { path: { organizerId } },
      // 명세에는 파일이 글자로 적혀 있다. 실제로는 폼 데이터를 그대로 보낸다
      body: { logo: "" },
      bodySerializer: () => form,
    }),
  );
}

export function removeLogo(organizerId: number): Promise<OrganizerPublicProfile> {
  return call(api.DELETE("/api/organizer/organizers/{organizerId}/public-profile/logo", { params: { path: { organizerId } } }));
}

export function changeMyProfile(body: Schemas["ChangeStaffProfileRequest"]): Promise<MyProfile> {
  return call(api.PUT("/api/organizer/account/profile", { body }));
}

/** 내가 참여한 주최자 — 누구나 보는 운영진 프로필과 같은 값이다 */
export async function getMyParticipations(staffAccountId: number): Promise<Participation[]> {
  const profile = await call(api.GET("/api/public/staff-profiles/{staffAccountId}", { params: { path: { staffAccountId } } }));
  return profile.participatedOrganizers;
}

/** 운영진 로그인을 없앤다. 지금 로그인도 끊긴다 */
export async function withdraw(): Promise<void> {
  await call(api.POST("/api/organizer/account/withdrawal"));
}
