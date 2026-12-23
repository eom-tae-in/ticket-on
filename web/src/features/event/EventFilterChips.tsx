import type { ReactNode } from "react";
import { ChipLink } from "@/shared/ui/Chip";
import { EVENT_TYPES, eventListHref, type EventListFilter, type EventType } from "./eventListFilter";

type EventFilterChipsProps = {
  filter: EventListFilter;
  /** 고른 유형의 카테고리. 유형을 고르지 않았으면 없다 */
  categoryNames?: string[];
};

/** 유형 거르기와, 유형을 골랐을 때 그 안의 카테고리 거르기 */
export function EventFilterChips({ filter, categoryNames }: EventFilterChipsProps) {
  return (
    <>
      <ChipRow label="유형">
        <ChipLink href={eventListHref(filter, { type: undefined, category: undefined })} selected={!filter.type} scroll={false}>
          전체
        </ChipLink>
        {(Object.keys(EVENT_TYPES) as EventType[]).map((type) => (
          <ChipLink key={type} href={eventListHref(filter, { type, category: undefined })} selected={filter.type === type} scroll={false}>
            {EVENT_TYPES[type]}
          </ChipLink>
        ))}
      </ChipRow>
      {categoryNames && (
        <ChipRow label="카테고리">
          {categoryNames.map((name) => {
            const selected = filter.category === name;
            return (
              // 고른 카테고리를 다시 누르면 그 유형 전체로 돌아간다
              <ChipLink key={name} href={eventListHref(filter, { category: selected ? undefined : name })} selected={selected} scroll={false}>
                {name}
              </ChipLink>
            );
          })}
        </ChipRow>
      )}
    </>
  );
}

function ChipRow({ label, children }: { label: string; children: ReactNode }) {
  return (
    <nav aria-label={label} className="flex shrink-0 gap-xs overflow-x-auto px-lg [scrollbar-width:none]">
      {children}
    </nav>
  );
}
