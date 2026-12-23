"use client";

import { RotateCcw, RotateCw } from "lucide-react";
import { textOf } from "@/shared/lib/fieldValues";
import { useSubmit } from "@/shared/lib/useSubmit";
import { Button } from "@/shared/ui/Button";
import { Form } from "@/shared/ui/Form";
import { FormError } from "@/shared/ui/FormError";
import { IconButton } from "@/shared/ui/IconButton";
import { TextField } from "@/shared/ui/TextField";
import type { SeatBlock } from "./eventSetupApi";

const ROTATION_STEP = 15;

type BlockPanelProps = {
  block: SeatBlock;
  onRename: (name: string) => Promise<void>;
  onRotate: (degrees: number) => void;
  onSelectSeats: () => void;
  onRemove: () => void;
};

/** 고른 블록의 이름과 각도 */
export function BlockPanel({ block, onRename, onRotate, onSelectSeats, onRemove }: BlockPanelProps) {
  const { submit, pending, fieldErrors, formError } = useSubmit((values: FormData) => onRename(textOf(values, "name")), {
    fieldOfCode: { BLOCK_NAME_ALREADY_TAKEN: "name", BLOCK_NAME_TAKEN_BY_ZONE: "name" },
  });

  return (
    <section aria-label="고른 블록" className="flex flex-col gap-md">
      <div className="flex flex-col gap-3xs">
        <h2 className="text-heading-small text-text-primary">{block.name} 블록</h2>
        <p className="text-body-small text-text-secondary">
          {block.rows}행 × {block.columns}열
        </p>
      </div>
      <Form onSubmit={submit} fieldErrors={fieldErrors} className="flex flex-col gap-xs">
        <TextField
          size="medium"
          label="블록 이름"
          name="name"
          maxLength={20}
          autoComplete="off"
          helper="예: 1층, 좌측 · 구역 이름과 겹칠 수 없습니다"
          defaultValue={block.name}
          error={fieldErrors.name}
          beside={
            <Button type="submit" variant="secondary" size="medium" pending={pending}>
              바꾸기
            </Button>
          }
        />
        <FormError error={formError} />
      </Form>
      <div className="flex flex-col gap-2xs">
        <p className="text-label-medium text-text-primary">각도</p>
        <div className="flex items-center gap-xs">
          <IconButton
            variant="secondary"
            label={`왼쪽으로 ${ROTATION_STEP}도 돌리기`}
            icon={<RotateCcw aria-hidden className="size-icon-lg" />}
            onClick={() => onRotate(block.angleDegrees - ROTATION_STEP)}
          />
          <span aria-live="polite" className="w-[48px] text-center text-body-medium text-text-primary tabular-nums">
            {block.angleDegrees}°
          </span>
          <IconButton
            variant="secondary"
            label={`오른쪽으로 ${ROTATION_STEP}도 돌리기`}
            icon={<RotateCw aria-hidden className="size-icon-lg" />}
            onClick={() => onRotate(block.angleDegrees + ROTATION_STEP)}
          />
        </div>
      </div>
      <div className="flex flex-wrap gap-xs">
        <Button variant="secondary" size="medium" onClick={onSelectSeats}>
          좌석 모두 고르기
        </Button>
        <Button variant="secondary" size="medium" onClick={onRemove}>
          블록 지우기
        </Button>
      </div>
    </section>
  );
}
