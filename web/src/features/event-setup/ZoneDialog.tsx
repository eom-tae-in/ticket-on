"use client";

import { Check } from "lucide-react";
import { useState } from "react";
import { textOf } from "@/shared/lib/fieldValues";
import { RadioField } from "@/shared/ui/RadioField";
import { RadioGroup } from "@/shared/ui/RadioGroup";
import { TextField } from "@/shared/ui/TextField";
import type { NewZone, Zone } from "./eventSetupApi";
import { FormDialog } from "@/shared/ui/FormDialog";
import { amountOf, MoneyField } from "./MoneyField";
import { nextZoneColor, zoneColors } from "./zoneColors";

type ZoneDialogProps = {
  zones: readonly Zone[];
  /** 고칠 구역. 새로 넣으면 없다 */
  zone?: Zone;
  onSave: (zone: NewZone) => Promise<void>;
  onClose: () => void;
};

/** 구역 추가와 고치기. 종류는 만든 뒤에 바꿀 수 없다 */
export function ZoneDialog({ zones, zone, onSave, onClose }: ZoneDialogProps) {
  const [colors] = useState(zoneColors);
  const [kind, setKind] = useState<Zone["kind"]>(zone?.kind ?? "DESIGNATED");
  const [color, setColor] = useState(() => zone?.color ?? nextZoneColor(colors, zones.map((used) => used.color)));

  return (
    <FormDialog
      title={zone ? "구역 고치기" : "구역 추가"}
      submitLabel={zone ? "고치기" : "추가하기"}
      onSubmit={(values) =>
        onSave({
          kind,
          name: textOf(values, "name"),
          color,
          basePrice: amountOf(textOf(values, "basePrice")) ?? 0,
          capacity: kind === "QUANTITY" ? (amountOf(textOf(values, "capacity")) ?? null) : null,
        })
      }
      onClose={onClose}
      fieldOfCode={{
        ZONE_NAME_ALREADY_TAKEN: "name",
        ZONE_NAME_TAKEN_BY_BLOCK: "name",
        ZONE_CAPACITY_REQUIRED: "capacity",
      }}
    >
      {(fieldErrors) => (
        <>
          {!zone && (
            <RadioGroup label="종류" stacked>
              <RadioField
                name="kind"
                label="지정형"
                description="배치도의 좌석을 하나하나 배정합니다. 관객이 자리를 고릅니다"
                checked={kind === "DESIGNATED"}
                onChange={() => setKind("DESIGNATED")}
              />
              <RadioField
                name="kind"
                label="수량형"
                description="스탠딩이나 전시처럼 정원만 정합니다. 관객은 매수만 고릅니다"
                checked={kind === "QUANTITY"}
                onChange={() => setKind("QUANTITY")}
              />
            </RadioGroup>
          )}
          <TextField
            size="medium"
            label="이름"
            name="name"
            maxLength={20}
            autoComplete="off"
            placeholder={kind === "DESIGNATED" ? "R석" : "스탠딩A"}
            defaultValue={zone?.name}
            error={fieldErrors.name}
          />
          <fieldset>
            <legend className="text-label-medium text-text-primary">색</legend>
            <div className="flex flex-wrap">
              {(colors.includes(color) ? colors : [color, ...colors]).map((option, index) => (
                <label key={option} className="relative flex size-control-md cursor-pointer items-center justify-center">
                  <input
                    type="radio"
                    name="color"
                    aria-label={`색 ${index + 1}`}
                    checked={option === color}
                    onChange={() => setColor(option)}
                    className="peer absolute inset-2xs cursor-pointer appearance-none rounded-md"
                  />
                  {/* 구역 색은 서버에 저장된 값이다 */}
                  <span className="pointer-events-none flex size-icon-lg items-center justify-center rounded-xs" style={{ background: option }}>
                    {option === color && <Check aria-hidden className="size-icon-sm text-icon-on-brand" />}
                  </span>
                </label>
              ))}
            </div>
          </fieldset>
          <MoneyField label="기본가 (원)" name="basePrice" helper="회차마다 다르면 다음 단계에서 조정합니다" defaultAmount={zone?.basePrice} error={fieldErrors.basePrice} />
          {kind === "QUANTITY" && (
            <MoneyField
              label="정원 (명)"
              name="capacity"
              helper="정원은 판매 수량 상한이지 동시 체류 인원이 아닙니다"
              defaultAmount={zone?.capacity}
              error={fieldErrors.capacity}
            />
          )}
        </>
      )}
    </FormDialog>
  );
}
