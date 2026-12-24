import { api, call } from "@/shared/api/client";
import type { components } from "@/shared/api/schema";

/** 로그인한 운영진의 프로필 */
export type MyProfile = components["schemas"]["MyStaffProfileResponse"];

export const MY_PROFILE_KEY = ["organizer", "my-profile"];

export function getMyProfile(): Promise<MyProfile> {
  return call(api.GET("/api/organizer/account/profile"));
}

export async function getRandomNickname(): Promise<string> {
  return (await call(api.GET("/api/auth/staff/random-nickname"))).nickname;
}
