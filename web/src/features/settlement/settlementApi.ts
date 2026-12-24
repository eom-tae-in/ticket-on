import { api, call } from "@/shared/api/client";
import type { components } from "@/shared/api/schema";
import type { EventPath } from "@/shared/event/organizerEventApi";

type Schemas = components["schemas"];

export type EventSettlement = Schemas["EventSettlementResponse"];
export type SettlementDeduction = Schemas["SettlementDeductionResponse"];

export function getEventSettlement(path: EventPath): Promise<EventSettlement> {
  return call(api.GET("/api/organizer/organizers/{organizerId}/events/{eventId}/settlement", { params: { path } }));
}
