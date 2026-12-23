import type { FloorPlan } from "./eventSetupApi";

export type ZoneSummary = FloorPlan["zones"][number] & {
  /** 관객이 앉거나 설 수 있는 자리의 수 */
  seatCount: number;
};

/** 구역마다의 자리 수. 꺼 둔 자리는 통로나 기둥이라 세지 않는다 */
export function summarizeZones({ zones, blocks }: FloorPlan): ZoneSummary[] {
  const seats = blocks.flatMap((block) => block.seats).filter(({ active }) => active);
  return zones.map((zone) => ({
    ...zone,
    seatCount: zone.capacity ?? seats.filter(({ zoneId }) => zoneId === zone.zoneId).length,
  }));
}

export function totalSeatsOf(zones: readonly ZoneSummary[]): number {
  return zones.reduce((total, { seatCount }) => total + seatCount, 0);
}
