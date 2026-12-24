"use client";

import { useQuery } from "@tanstack/react-query";
import { QueryView } from "@/shared/layout/QueryView";
import { mapBounds, SEAT_PITCH, STAGE_SIZE, stagePosition } from "@/shared/seatmap/geometry";
import { getSeatingTemplates, SEATING_TEMPLATES_KEY, type SeatingTemplate } from "./eventSetupApi";

type TemplatePickerProps = { disabled?: boolean; onPick: (template: SeatingTemplate) => void };

/** 규모에 맞춰 고르는 시작 배치. 블록만 얹고 구역은 주최자가 칠한다 */
export function TemplatePicker({ disabled = false, onPick }: TemplatePickerProps) {
  const templates = useQuery({ queryKey: SEATING_TEMPLATES_KEY, queryFn: getSeatingTemplates, staleTime: Infinity });

  return (
    <QueryView query={templates}>
      {(list) => (
        <ul className="grid grid-cols-2 gap-sm">
          {list.map((template) => (
            <li key={template.template}>
              <button
                type="button"
                disabled={disabled}
                onClick={() => onPick(template)}
                className="flex size-full flex-col items-center gap-2xs rounded-md border border-border-default bg-bg-surface p-sm hover:border-border-brand hover:bg-bg-subtle disabled:cursor-not-allowed disabled:opacity-50"
              >
                <Preview template={template} />
                <span className="text-label-medium text-text-primary">{template.name}</span>
                <span className="text-caption text-text-secondary">
                  {template.seatCount > 0 ? `${template.seatCount}석` : "블록을 직접 더합니다"}
                </span>
              </button>
            </li>
          ))}
        </ul>
      )}
    </QueryView>
  );
}

function Preview({ template: { blocks } }: { template: SeatingTemplate }) {
  const bounds = mapBounds(null, blocks);
  const stage = stagePosition(null, blocks);

  if (blocks.length === 0) {
    return <span aria-hidden className="h-[64px] w-[96px] rounded-sm border border-dashed border-border-strong" />;
  }
  return (
    <svg
      aria-hidden
      viewBox={`${bounds.left} ${bounds.top} ${bounds.right - bounds.left} ${bounds.bottom - bounds.top}`}
      className="h-[64px] w-[96px]"
    >
      <rect {...stage} {...STAGE_SIZE} rx={5} className="fill-seat-stage" />
      {blocks.map(({ name, rows, columns, position, angleDegrees }) => {
        const [width, height] = [columns * SEAT_PITCH, rows * SEAT_PITCH];
        return (
          <rect
            key={name}
            {...position}
            width={width}
            height={height}
            rx={6}
            transform={`rotate(${angleDegrees} ${position.x + width / 2} ${position.y + height / 2})`}
            className="fill-icon-secondary"
          />
        );
      })}
    </svg>
  );
}
