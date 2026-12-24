"use client";

import { Pencil, Plus, Trash2 } from "lucide-react";
import { formatNumber, formatWon } from "@/shared/lib/money";
import { Button } from "@/shared/ui/Button";
import { IconButton } from "@/shared/ui/IconButton";
import { SummaryRow } from "@/shared/ui/SummaryRow";
import { ZoneLegendItem } from "@/shared/ui/ZoneLegendItem";
import type { FloorPlan, Zone } from "./eventSetupApi";
import { summarizeZones, totalSeatsOf } from "./zoneSummary";

type ZonePanelProps = {
  plan: FloorPlan;
  /** 판매 제외한 좌석 수 */
  staffSeatCount: number;
  onAdd: () => void;
  onEdit: (zone: Zone) => void;
  onRemove: (zone: Zone) => void;
};

/** 구역의 목록과 자리 수 합계 */
export function ZonePanel({ plan, staffSeatCount, onAdd, onEdit, onRemove }: ZonePanelProps) {
  const zones = summarizeZones(plan);
  const unassigned = plan.blocks.flatMap(({ seats }) => seats).filter(({ active, zoneId }) => active && !zoneId).length;

  return (
    <section aria-label="구역" className="flex flex-col gap-sm">
      <h2 className="text-heading-small text-text-primary">구역</h2>
      {zones.length > 0 ? (
        <ul className="flex flex-col">
          {zones.map((zone) => (
            <li key={zone.zoneId} className="flex min-h-control-md items-center gap-2xs">
              <span className="min-w-0 flex-1">
                <ZoneLegendItem color={zone.color} name={zone.name}>
                  {formatWon(zone.basePrice)}
                  {zone.kind === "QUANTITY" && " · 수량형"}
                </ZoneLegendItem>
              </span>
              <IconButton
                size="small"
                label={`${zone.name} 고치기`}
                icon={<Pencil aria-hidden className="size-icon-md" />}
                onClick={() => onEdit(zone)}
              />
              <IconButton
                size="small"
                label={`${zone.name} 지우기`}
                icon={<Trash2 aria-hidden className="size-icon-md" />}
                onClick={() => onRemove(zone)}
              />
            </li>
          ))}
        </ul>
      ) : (
        <p className="text-body-small text-text-secondary">
          구역은 가격이 같은 자리의 묶음입니다. 스탠딩이나 전시처럼 좌석이 없으면 배치도 없이 구역만 더하면 됩니다.
        </p>
      )}
      <div>
        <Button variant="secondary" size="medium" leadingIcon={<Plus aria-hidden className="size-icon-md" />} onClick={onAdd}>
          구역 추가
        </Button>
      </div>
      {(zones.length > 0 || unassigned > 0) && (
        <dl className="flex flex-col gap-2xs rounded-md bg-bg-subtle p-sm">
          {zones.map(({ zoneId, name, seatCount }) => (
            <SummaryRow key={zoneId} label={name}>
              {formatNumber(seatCount)}석
            </SummaryRow>
          ))}
          {unassigned > 0 && <SummaryRow label="구역을 정하지 않은 좌석">{formatNumber(unassigned)}석</SummaryRow>}
          {staffSeatCount > 0 && <SummaryRow label="관계자석 (판매 제외)">{formatNumber(staffSeatCount)}석</SummaryRow>}
          <div className="flex items-center justify-between border-t border-border-default pt-xs text-heading-small text-text-primary">
            <dt>전체</dt>
            <dd className="text-heading-medium">{formatNumber(totalSeatsOf(zones))}석</dd>
          </div>
        </dl>
      )}
    </section>
  );
}
