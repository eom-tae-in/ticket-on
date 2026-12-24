import { api, call } from "@/shared/api/client";
import type { components } from "@/shared/api/schema";

type Schemas = components["schemas"];

export type CheckinDesk = Schemas["CheckinDeskResponse"];
export type EntryJudgement = Schemas["EntryJudgementResponse"];
export type ManualSearchResult = Schemas["ManualSearchResponse"];
export type FoundTicket = ManualSearchResult["tickets"][number];
export type ManualSearch = Schemas["ManualSearchRequest"];
export type TicketlessEntry = Schemas["TicketlessEntryRequest"];

export const CHECKIN_DESK_KEY = ["checkin", "desk"];
export const STAFF_NICKNAME_KEY = ["checkin", "staff-nickname"];

export async function logInCheckin(body: Schemas["LogInCheckinRequest"]): Promise<void> {
  await call(api.POST("/api/auth/checkin/login", { body }), { loginOptional: true });
}

export async function logOutCheckin(): Promise<void> {
  await call(api.POST("/api/auth/checkin/logout"), { loginOptional: true });
}

export async function getDesk(): Promise<CheckinDesk> {
  return call(api.GET("/api/checkin/desk"));
}

export async function chooseEntrance(entranceId: number): Promise<CheckinDesk> {
  return call(api.PUT("/api/checkin/entrance", { body: { entranceId } }));
}

export async function scanTicket(qrText: string, force: boolean): Promise<EntryJudgement> {
  return call(api.POST("/api/checkin/scans", { body: { qrText, force } }));
}

export async function searchTickets(body: ManualSearch): Promise<ManualSearchResult> {
  return call(api.POST("/api/checkin/manual-searches", { body }));
}

export async function enterFoundTicket(ticketId: number, force: boolean): Promise<EntryJudgement> {
  return call(api.POST("/api/checkin/manual-entries", { body: { ticketId, force } }));
}

export async function enterWithoutTicket(body: TicketlessEntry): Promise<void> {
  await call(api.POST("/api/checkin/ticketless-entries", { body }));
}

/** 처리한 사람으로 남을 이름 — 운영진이 연 화면에서만 부른다 */
export async function getStaffNickname(): Promise<string> {
  return (await call(api.GET("/api/organizer/account/profile"))).nickname;
}
