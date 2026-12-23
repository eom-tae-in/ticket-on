"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { Card } from "@/shared/layout/Card";
import { Banner } from "@/shared/ui/Banner";
import { FormError } from "@/shared/ui/FormError";
import { RadioField } from "@/shared/ui/RadioField";
import { RadioGroup } from "@/shared/ui/RadioGroup";
import { Select } from "@/shared/ui/Select";
import { Switch } from "@/shared/ui/Switch";
import { TextField } from "@/shared/ui/TextField";
import { formatLead, toBookingForm, toBookingSettings, type BookingForm } from "./bookingForm";
import { formatRate, rateAt, selectableRates, STANDARD_TIERS } from "./cancellationPolicy";
import type { StepProps } from "./EventSetup";
import { eventListKey, eventPartKey, getFloorPlan, saveBookingSettings } from "./eventSetupApi";
import { describeSeatLimit } from "./seatLimit";
import { SetupFrame, StepSection, StepTitle } from "./SetupFrame";
import { useAutoSave } from "./useAutoSave";
import { summarizeZones, totalSeatsOf } from "./zoneSummary";

const VISIBILITIES: { value: BookingForm["visibility"]; label: string; description: string }[] = [
  { value: "PUBLIC", label: "공개", description: "목록·검색에 나옵니다" },
  { value: "LINK_ONLY", label: "링크 전용", description: "링크를 아는 사람만 — 목록·검색에 안 나옵니다" },
  { value: "PASSWORD_PROTECTED", label: "암호 보호", description: "링크 + 암호 — 유료 내부 행사용" },
];
const TICKET_BASES: { value: BookingForm["ticketBasis"]; label: string }[] = [
  { value: "PER_DATE", label: "날짜별" },
  { value: "EVENT_TOTAL", label: "행사 전체" },
  { value: "UNLIMITED", label: "제한 없음" },
];
const SESSION_CHOICES: { value: BookingForm["sessionChoice"]; label: string }[] = [
  { value: "NONE", label: "제한 없음" },
  { value: "ONE_SESSION_PER_DATE", label: "하루에 한 회차만" },
  { value: "ONE_SESSION_PER_EVENT", label: "행사 전체에서 한 회차만" },
];
const LEAD_MINUTES = [0, 30, 60, 90, 120, 180, 360, 720, 1440];
const AGES = [7, 12, 15, 19];
const DEFAULT_TICKET_LIMIT = "4";

/** 5단계 판매 설정 — 모두 처음 값이 있어 그대로 넘어가도 된다 */
export function BookingStep({ path, wizard }: StepProps) {
  const queryClient = useQueryClient();
  const [form, setForm] = useState(() => toBookingForm(wizard.bookingSettings));
  const floorPlan = useQuery({ queryKey: eventPartKey(path, "floor-plan"), queryFn: () => getFloorPlan(path) });

  const { save, track, pending, fieldErrors, formError, clearFieldErrors } = useAutoSave(form, sendSettings, {
    fieldOfCode: { EVENT_PASSWORD_REQUIRED: "newPassword" },
  });

  async function sendSettings(values: BookingForm) {
    const saved = await saveBookingSettings(path, toBookingSettings(values));
    queryClient.setQueryData(eventPartKey(path, "wizard"), saved);
    void queryClient.invalidateQueries({ queryKey: eventListKey(path.organizerId) });
  }

  const { passwordSet } = wizard.bookingSettings;
  const totalSeats = floorPlan.data ? totalSeatsOf(summarizeZones(floorPlan.data)) : 0;
  const seatLimit = describeSeatLimit(Number(form.maxSeats), totalSeats);

  /** 글자를 적는 칸 — 칸을 벗어날 때 저장한다 */
  function type(patch: Partial<BookingForm>) {
    const changed = { ...form, ...patch };
    setForm(changed);
    track(changed);
  }

  /** 고르는 칸 — 바로 저장한다. 암호 보호는 암호를 적어야 저장할 수 있어 기다린다 */
  function pick(patch: Partial<BookingForm>) {
    const changed = { ...form, ...patch };
    setForm(changed);
    track(changed);
    if (isReady(changed)) {
      void save(changed);
    }
  }

  function isReady(values: BookingForm): boolean {
    return values.visibility !== "PASSWORD_PROTECTED" || passwordSet || values.newPassword.trim() !== "";
  }

  const textField = (name: "newPassword" | "opensAt" | "maxSeats" | "maxTickets", serverName: string) => ({
    value: form[name],
    error: fieldErrors[serverName],
    onChange: (event: { target: { value: string } }) => {
      type({ [name]: event.target.value });
      clearFieldErrors(serverName);
    },
    onBlur: () => {
      if (isReady(form)) {
        void save(form);
      }
    },
  });

  return (
    <SetupFrame
      organizerId={path.organizerId}
      wizard={wizard}
      step="BOOKING_SETTINGS"
      saving={pending}
      onLeave={async () => ((await save(form)) ? path.eventId : undefined)}
      footnote="5~6단계는 기본값이 있어 건너뛰어도 됩니다"
    >
      <div className="flex flex-col gap-3xl">
        <StepTitle title="판매 설정">전부 기본값이 채워져 있습니다. 바꿀 것만 고치고 넘어가도 됩니다.</StepTitle>
        <FormError error={formError} />

        <StepSection title="공개 수준">
          <RadioGroup label="누가 볼 수 있나요" stacked>
            {VISIBILITIES.map(({ value, label, description }) => (
              <RadioField
                key={value}
                name="visibility"
                label={label}
                description={description}
                checked={form.visibility === value}
                onChange={() => pick({ visibility: value })}
              />
            ))}
          </RadioGroup>
          {form.visibility === "PASSWORD_PROTECTED" && (
            <TextField
              size="medium"
              label={passwordSet ? "새 암호" : "암호"}
              autoComplete="off"
              helper={passwordSet ? "암호가 걸려 있습니다. 바꿀 때만 적어 주세요" : "관객에게 링크와 함께 알려 주세요"}
              {...textField("newPassword", "newPassword")}
            />
          )}
        </StepSection>

        <StepSection title="예매 기간">
          <div className="grid items-start gap-md md:grid-cols-2">
            <TextField
              size="medium"
              type="datetime-local"
              label="예매 오픈"
              helper="비워 두면 판매 시작을 누르는 순간 열립니다"
              {...textField("opensAt", "bookingOpensAt")}
            />
            <Select
              size="medium"
              label="예매 종료 (회차마다)"
              helper={form.bookingCloseLeadMinutes === form.checkinOpenLeadMinutes ? "검표 시작과 같은 시각입니다" : undefined}
              error={fieldErrors.bookingCloseLeadMinutes}
              value={form.bookingCloseLeadMinutes}
              options={leadOptions(form.bookingCloseLeadMinutes)}
              onChange={(event) => pick({ bookingCloseLeadMinutes: Number(event.target.value) })}
            />
          </div>
        </StepSection>

        <StepSection title="매수 제한">
          <div className="grid items-start gap-md md:grid-cols-2">
            <TextField
              size="medium"
              type="number"
              min={1}
              label="한 번에 고를 수 있는 좌석"
              helper={seatLimit.text}
              {...textField("maxSeats", "maxSeatsPerSelection")}
            />
            {form.ticketBasis !== "UNLIMITED" && (
              <TextField
                size="medium"
                type="number"
                min={1}
                label="1인 총 매수"
                helper="한 사람이 살 수 있는 총 장수 · 아래 기준으로 셉니다"
                {...textField("maxTickets", "ticketsPerPersonLimit.maxTickets")}
              />
            )}
          </div>
          {seatLimit.warning && (
            <Banner tone="warning" title={`${form.maxSeats}석${seatLimit.text ? `은 ${seatLimit.text}` : "은 많은 편입니다"}`}>
              한 사람이 객석의 상당 부분을 가져갈 수 있습니다. 단체 관람을 받는 행사면 그대로 두어도 됩니다.
            </Banner>
          )}
          <RadioGroup label="1인 총 매수를 세는 기준">
            {TICKET_BASES.map(({ value, label }) => (
              <RadioField
                key={value}
                name="ticketBasis"
                label={label}
                checked={form.ticketBasis === value}
                onChange={() => pick({ ticketBasis: value, maxTickets: form.maxTickets || DEFAULT_TICKET_LIMIT })}
              />
            ))}
          </RadioGroup>
          <RadioGroup label="회차 선택" error={fieldErrors.sessionChoice}>
            {SESSION_CHOICES.map(({ value, label }) => (
              <RadioField
                key={value}
                name="sessionChoice"
                label={label}
                checked={form.sessionChoice === value}
                onChange={() => pick({ sessionChoice: value })}
              />
            ))}
          </RadioGroup>
        </StepSection>

        <StepSection title="현장">
          <Card>
            <div className="flex items-center justify-between gap-md">
              <div className="flex flex-col gap-3xs">
                <p className="text-label-medium text-text-primary">재입장 허용</p>
                <p className="text-body-small text-text-secondary">
                  켜면 같은 QR로 여러 번 입장할 수 있습니다. 팔찌나 도장 같은 현장 수단을 함께 쓰세요.
                </p>
              </div>
              <Switch label="재입장 허용" checked={form.reentryAllowed} onCheckedChange={(reentryAllowed) => pick({ reentryAllowed })} />
            </div>
            <div className="grid items-start gap-md md:grid-cols-2">
              <Select
                size="medium"
                label="검표 시작"
                helper="그 전에 찍으면 입장할 수 있는 시각을 알려 주고 거부합니다"
                error={fieldErrors.checkinOpenLeadMinutes}
                value={form.checkinOpenLeadMinutes}
                options={leadOptions(form.checkinOpenLeadMinutes)}
                onChange={(event) => pick({ checkinOpenLeadMinutes: Number(event.target.value) })}
              />
              <Select
                size="medium"
                label="연령 제한"
                helper={
                  form.minimumAge ? "생년월일은 관객이 적은 값이라 확인되지 않습니다. 현장에서 신분증으로 확인해 주세요" : undefined
                }
                error={fieldErrors.minimumAge}
                value={form.minimumAge ?? ""}
                options={ageOptions(form.minimumAge)}
                onChange={(event) => pick({ minimumAge: event.target.value ? Number(event.target.value) : null })}
              />
            </div>
          </Card>
        </StepSection>

        <StepSection
          title="취소·환불 규정"
          description="소비자분쟁해결기준이 기본입니다. 관객에게 유리한 쪽으로만 바꿀 수 있고, 예매가 열리면 고정됩니다."
        >
          <ul className="rounded-lg border border-border-default">
            {STANDARD_TIERS.map(({ fromDaysBefore, deductionRatePercent: standard, label }) => (
              <CancellationRow
                key={fromDaysBefore}
                label={label}
                standard={standard}
                rate={rateAt(form.cancellationFeeTiers, fromDaysBefore)}
                onChange={(rate) =>
                  pick({
                    cancellationFeeTiers: STANDARD_TIERS.map((tier) => ({
                      fromDaysBefore: tier.fromDaysBefore,
                      deductionRatePercent:
                        tier.fromDaysBefore === fromDaysBefore ? rate : rateAt(form.cancellationFeeTiers, tier.fromDaysBefore),
                    })),
                  })
                }
              />
            ))}
          </ul>
        </StepSection>
      </div>
    </SetupFrame>
  );
}

type CancellationRowProps = { label: string; standard: number; rate: number; onChange: (rate: number) => void };

function CancellationRow({ label, standard, rate, onChange }: CancellationRowProps) {
  return (
    <li className="flex min-h-[52px] flex-wrap items-center justify-between gap-md border-t border-border-subtle px-md py-xs text-body-medium first:border-t-0">
      <span className="text-text-primary">{label}</span>
      <span className="flex items-center gap-sm">
        {rate < standard && (
          <span className="text-caption text-text-success">
            기준 {formatRate(standard)}보다 {standard - rate}%p 적게 뗍니다
          </span>
        )}
        {standard === 0 ? (
          <span className="px-md text-text-secondary">{formatRate(0)}</span>
        ) : (
          <select
            aria-label={`${label} 공제율`}
            value={rate}
            onChange={(event) => onChange(Number(event.target.value))}
            className="h-control-sm rounded-md border border-border-strong bg-bg-surface px-sm text-body-medium text-text-primary focus:outline-2 focus:-outline-offset-2 focus:outline-border-focus"
          >
            {withCurrent(selectableRates(standard), rate).map((option) => (
              <option key={option} value={option}>
                {formatRate(option)}
              </option>
            ))}
          </select>
        )}
      </span>
    </li>
  );
}

/** 화면에 없는 값으로 저장돼 있어도 그대로 보인다 */
function withCurrent(options: readonly number[], current: number | null | undefined): number[] {
  return current === null || current === undefined || options.includes(current) ? [...options] : [...options, current];
}

function leadOptions(current: number) {
  return withCurrent(LEAD_MINUTES, current).map((minutes) => ({ value: String(minutes), label: `회차 ${minutes === 0 ? "" : "시작 "}${formatLead(minutes)}` }));
}

function ageOptions(current: number | null | undefined) {
  return [{ value: "", label: "제한 없음" }, ...withCurrent(AGES, current).map((age) => ({ value: String(age), label: `만 ${age}세 이상` }))];
}
