import { api, call } from "@/shared/api/client";
import type { components } from "@/shared/api/schema";

type Schemas = components["schemas"];

export type SettlementListItem = Schemas["SettlementListItemResponse"];
export type SettlementReview = Schemas["SettlementReviewResponse"];
export type MarketingOverview = Schemas["MarketingOverviewResponse"];
export type MarketingMail = Schemas["MarketingMailRequest"];
export type BlockList = Schemas["BlockListResponse"];
export type AdminAccount = Schemas["AdminAccountResponse"];

export const SETTLEMENTS_KEY = ["admin", "settlements"];
export const MARKETING_KEY = ["admin", "marketing-mails"];
export const BLOCK_LIST_KEY = ["admin", "block-list"];
export const ADMIN_ACCOUNTS_KEY = ["admin", "admin-accounts"];

export async function getSettlements(): Promise<SettlementListItem[]> {
  return (await call(api.GET("/api/admin/settlements"))).items;
}

export function getSettlementReview(eventId: number): Promise<SettlementReview> {
  return call(api.GET("/api/admin/settlements/{eventId}", { params: { path: { eventId } } }));
}

/** 보낸 금액과 계좌를 함께 보낸다. 그사이 바뀌었으면 서버가 막는다 */
export async function completeSettlement(eventId: number, sent: Schemas["CompleteSettlementRequest"]): Promise<void> {
  await call(api.POST("/api/admin/settlements/{eventId}/completion", { params: { path: { eventId } }, body: sent }));
}

export function getMarketingOverview(): Promise<MarketingOverview> {
  return call(api.GET("/api/admin/marketing-mails"));
}

export async function sendTestMarketingMail(mail: MarketingMail): Promise<void> {
  await call(api.POST("/api/admin/marketing-mails/test", { body: mail }));
}

/** @returns 받을 사람 수 */
export async function sendMarketingMail(mail: MarketingMail): Promise<number> {
  return (await call(api.POST("/api/admin/marketing-mails", { body: mail }))).recipients;
}

export function getBlockList(): Promise<BlockList> {
  return call(api.GET("/api/admin/block-list"));
}

export async function liftStaffBlock(blockId: number): Promise<void> {
  await call(api.POST("/api/admin/block-list/staff/{blockId}/lift", { params: { path: { blockId } } }));
}

export async function getAdminAccounts(): Promise<AdminAccount[]> {
  return (await call(api.GET("/api/admin/super/admin-accounts"))).accounts;
}

export async function issueAdminAccount(account: Schemas["IssueAdminAccountRequest"]): Promise<void> {
  await call(api.POST("/api/admin/super/admin-accounts", { body: account }));
}
