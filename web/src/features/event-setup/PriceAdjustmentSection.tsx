"use client";

import { EllipsisVertical, Plus } from "lucide-react";
import { useState } from "react";
import { ApiError } from "@/shared/api/ApiError";
import { formatWon } from "@/shared/lib/money";
import { weekdayOf } from "@/shared/lib/koreanTime";
import { useAction } from "@/shared/lib/useAction";
import { Button } from "@/shared/ui/Button";
import { IconButton } from "@/shared/ui/IconButton";
import { Menu } from "@/shared/ui/Menu";
import { RadioField } from "@/shared/ui/RadioField";
import { RadioGroup } from "@/shared/ui/RadioGroup";
import { Table, TableCell, TableRow } from "@/shared/ui/Table";
import { formatSession } from "@/shared/lib/sessionTime";
import { CheckboxGroup } from "@/shared/ui/CheckboxGroup";
import { changePriceAdjustment, type EventPath, type PriceAdjustment, type Pricing, type SessionPrices } from "./eventSetupApi";
import { FormDialog } from "@/shared/ui/FormDialog";
import { MoneyField } from "./MoneyField";
import { adjustedPrice, formatAdjustment } from "./prices";
import { SectionNote, StepSection } from "./SetupFrame";

type PriceAdjustmentSectionProps = { path: EventPath; pricing: Pricing; onSaved: () => Promise<unknown> };

/** 회차별 조정 — 조정한 회차만 한 줄씩 보이고 나머지는 한 줄로 묶는다 */
export function PriceAdjustmentSection({ path, pricing: { zones, sessions }, onSaved }: PriceAdjustmentSectionProps) {
  const [editing, setEditing] = useState<SessionPrices | "new">();
  const adjusted = sessions.filter(({ priceAdjustment }) => formatAdjustment(priceAdjustment) !== "조정 없음");
  const reset = useAction(async ({ sessionId }: SessionPrices) => {
    await changePriceAdjustment({ ...path, sessionId }, { kind: "NONE" });
    await onSaved();
  });

  return (
    <StepSection title="회차별 조정" description="평일·주말, 프리뷰처럼 회차마다 다를 때만. 퍼센트는 100원 단위로 내림합니다.">
      {sessions.length > 0 && zones.length > 0 ? (
        <>
          <Table
            label="회차별 가격"
            columns={[
              { label: "회차" },
              { label: "조정" },
              ...zones.map(({ name }) => ({ label: name, align: "end" as const })),
              { label: "메뉴", hidden: true, width: "w-[60px]" },
            ]}
          >
            {adjusted.map((session) => (
              <TableRow key={session.sessionId}>
                <TableCell>
                  <span className="text-text-primary">{formatSession(session)}</span>
                </TableCell>
                <TableCell>
                  <span className="text-text-primary">{formatAdjustment(session.priceAdjustment)}</span>
                </TableCell>
                {zones.map(({ zoneId }) => (
                  <TableCell key={zoneId} align="end">
                    <span className="text-text-primary">{formatPrice(session.prices.find((price) => price.zoneId === zoneId)?.price)}</span>
                  </TableCell>
                ))}
                <TableCell align="end">
                  <Menu
                    label={`${formatSession(session)} 조정`}
                    align="end"
                    items={[
                      { label: "고치기", onSelect: () => setEditing(session) },
                      { label: "조정 없애기", onSelect: () => reset.run(session) },
                    ]}
                    trigger={(button) => (
                      <IconButton
                        {...button}
                        label={`${formatSession(session)} 조정 메뉴`}
                        icon={<EllipsisVertical aria-hidden className="size-icon-lg" />}
                      />
                    )}
                  />
                </TableCell>
              </TableRow>
            ))}
            {adjusted.length < sessions.length && (
              <TableRow>
                <TableCell>
                  <span className="text-text-primary">{adjusted.length > 0 ? "그 외 회차" : "모든 회차"}</span>
                </TableCell>
                <TableCell>조정 없음</TableCell>
                {zones.map(({ zoneId, basePrice }) => (
                  <TableCell key={zoneId} align="end">
                    <span className="text-text-primary">{formatWon(basePrice)}</span>
                  </TableCell>
                ))}
                <TableCell />
              </TableRow>
            )}
          </Table>
          <div>
            <Button
              variant="secondary"
              size="medium"
              leadingIcon={<Plus aria-hidden className="size-icon-md" />}
              onClick={() => setEditing("new")}
            >
              회차 조정하기
            </Button>
          </div>
        </>
      ) : (
        <SectionNote>
          {sessions.length === 0 ? "2단계에서 회차를 넣으면 회차마다 가격을 조정할 수 있습니다." : "구역을 먼저 만들어 주세요."}
        </SectionNote>
      )}
      {editing && (
        <AdjustmentDialog
          zones={zones}
          sessions={sessions}
          session={editing === "new" ? undefined : editing}
          onSave={async (sessionIds, adjustment) => {
            for (const sessionId of sessionIds) {
              await changePriceAdjustment({ ...path, sessionId }, adjustment);
            }
            await onSaved();
          }}
          onClose={() => setEditing(undefined)}
        />
      )}
    </StepSection>
  );
}

function formatPrice(price: number | null | undefined): string {
  return price ? formatWon(price) : "0원 이하";
}

type AdjustmentDialogProps = {
  zones: Pricing["zones"];
  sessions: readonly SessionPrices[];
  /** 고칠 회차. 새로 조정하면 없고, 여러 회차를 함께 고른다 */
  session?: SessionPrices;
  onSave: (sessionIds: readonly number[], adjustment: PriceAdjustment) => Promise<void>;
  onClose: () => void;
};

function AdjustmentDialog({ zones, sessions, session, onSave, onClose }: AdjustmentDialogProps) {
  const saved = session?.priceAdjustment;
  const savedValue = saved?.amount ?? saved?.percent ?? 0;
  const [selected, setSelected] = useState<ReadonlySet<number>>(new Set(session && [session.sessionId]));
  const [kind, setKind] = useState<"AMOUNT" | "PERCENT">(saved?.kind === "AMOUNT" ? "AMOUNT" : "PERCENT");
  const [sign, setSign] = useState<1 | -1>(savedValue > 0 ? 1 : -1);
  const [value, setValue] = useState(Math.abs(savedValue));
  const weekend = sessions.filter(({ date }) => ["토", "일"].includes(weekdayOf(date))).map(({ sessionId }) => sessionId);
  const adjustment: PriceAdjustment = kind === "AMOUNT" ? { kind, amount: sign * value } : { kind, percent: sign * value };

  return (
    <FormDialog
      title={session ? `${formatSession(session)} 조정` : "회차 조정하기"}
      submitLabel={session ? "고치기" : "조정하기"}
      onSubmit={async () => {
        if (selected.size === 0) {
          throw ApiError.ofField("sessions", "조정할 회차를 골라 주세요.");
        }
        await onSave([...selected], adjustment);
      }}
      onClose={onClose}
    >
      {(fieldErrors) => (
        <>
          {!session && (
            <CheckboxGroup
              label="회차"
              options={sessions.map((option) => ({ id: option.sessionId, label: formatSession(option) }))}
              selected={selected}
              onChange={setSelected}
              error={selected.size === 0 ? fieldErrors.sessions : undefined}
              action={
                weekend.length > 0 &&
                weekend.length < sessions.length && (
                  <div className="-mx-md">
                    <Button variant="tertiary" size="medium" onClick={() => setSelected(new Set(weekend))}>
                      토·일 회차만 고르기
                    </Button>
                  </div>
                )
              }
            />
          )}
          <RadioGroup label="방식">
            <RadioField name="kind" label="퍼센트 (%)" checked={kind === "PERCENT"} onChange={() => setKind("PERCENT")} />
            <RadioField name="kind" label="금액 (원)" checked={kind === "AMOUNT"} onChange={() => setKind("AMOUNT")} />
          </RadioGroup>
          <RadioGroup label="기본가에서">
            <RadioField name="sign" label="빼기" checked={sign === -1} onChange={() => setSign(-1)} />
            <RadioField name="sign" label="더하기" checked={sign === 1} onChange={() => setSign(1)} />
          </RadioGroup>
          <MoneyField
            label={kind === "PERCENT" ? "퍼센트 (%)" : "금액 (원)"}
            name="value"
            helper={kind === "PERCENT" ? "조정한 가격은 100원 단위로 내립니다" : undefined}
            defaultAmount={value}
            onAmountChange={(amount) => setValue(amount ?? 0)}
            error={fieldErrors.percent ?? fieldErrors.amount}
          />
          <dl aria-label="조정한 가격" className="flex flex-col gap-2xs rounded-md bg-bg-subtle p-sm">
            {zones.map(({ zoneId, name, basePrice }) => {
              const price = adjustedPrice(basePrice, adjustment);
              return (
                <div key={zoneId} className="flex justify-between gap-md text-body-small text-text-secondary">
                  <dt>{name}</dt>
                  <dd className="tabular-nums">
                    {formatWon(basePrice)} → <span className="text-label-medium text-text-primary">{formatPrice(price > 0 ? price : null)}</span>
                  </dd>
                </div>
              );
            })}
          </dl>
        </>
      )}
    </FormDialog>
  );
}
