import { api, call } from "@/shared/api/client";
import type { components } from "@/shared/api/schema";
import type { EventPath } from "@/shared/event/organizerEventApi";

type Schemas = components["schemas"];

export type Entrance = Schemas["EntranceResponse"];
export type CheckinAccount = Schemas["CheckinAccountResponse"];
export type IssuedCheckinAccount = Schemas["IssuedCheckinAccountResponse"];

export async function getEntrances(path: EventPath): Promise<Entrance[]> {
  return (await call(api.GET("/api/organizer/organizers/{organizerId}/events/{eventId}/entrances", { params: { path } }))).entrances;
}

export async function addEntrance(path: EventPath, name: string): Promise<void> {
  await call(api.POST("/api/organizer/organizers/{organizerId}/events/{eventId}/entrances", { params: { path }, body: { name } }));
}

export async function renameEntrance(path: EventPath & { entranceId: number }, name: string): Promise<void> {
  await call(
    api.PUT("/api/organizer/organizers/{organizerId}/events/{eventId}/entrances/{entranceId}", { params: { path }, body: { name } }),
  );
}

export async function removeEntrance(path: EventPath & { entranceId: number }): Promise<void> {
  await call(api.DELETE("/api/organizer/organizers/{organizerId}/events/{eventId}/entrances/{entranceId}", { params: { path } }));
}

export async function getCheckinAccount(path: EventPath): Promise<CheckinAccount> {
  return call(api.GET("/api/organizer/organizers/{organizerId}/events/{eventId}/checkin-account", { params: { path } }));
}

export async function issueCheckinAccount(path: EventPath): Promise<IssuedCheckinAccount> {
  return call(api.POST("/api/organizer/organizers/{organizerId}/events/{eventId}/checkin-account", { params: { path } }));
}

/** 로그인된 기기가 모두 끊긴다는 것을 확인받은 뒤에 부른다 */
export async function reissueCheckinPassword(path: EventPath): Promise<IssuedCheckinAccount> {
  return call(
    api.POST("/api/organizer/organizers/{organizerId}/events/{eventId}/checkin-account/password-reissue", {
      params: { path },
      body: { disconnectConfirmed: true },
    }),
  );
}

/** 운영진이 이 행사를 검표하겠다고 고른다. 검표 화면은 여기서 고른 행사를 보인다 */
export async function chooseCheckinEvent(path: EventPath): Promise<void> {
  await call(api.PUT("/api/checkin/event", { body: path }));
}
