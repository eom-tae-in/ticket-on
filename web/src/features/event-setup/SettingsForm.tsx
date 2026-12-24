"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { formatMonthDayWeekday, formatTime } from "@/shared/lib/koreanTime";
import { useAction } from "@/shared/lib/useAction";
import { useSubmit } from "@/shared/lib/useSubmit";
import { venueChangePage } from "@/shared/navigation/organizerPages";
import { Button, ButtonLink } from "@/shared/ui/Button";
import { FormError } from "@/shared/ui/FormError";
import { Select } from "@/shared/ui/Select";
import { Switch } from "@/shared/ui/Switch";
import { TextArea } from "@/shared/ui/TextArea";
import { TextField } from "@/shared/ui/TextField";
import { useToast } from "@/shared/ui/Toast";
import { categoryNamesOf, isOtherCategory, toBasicForm, toBasicInformation } from "./basicForm";
import { toBookingForm, toBookingSettings, type BookingForm } from "./bookingForm";
import { ageOptions, DEFAULT_TICKET_LIMIT, leadOptions, SESSION_CHOICES, TICKET_BASES, VISIBILITIES } from "./bookingOptions";
import { CancellationPolicyField } from "./CancellationPolicyField";
import type { EditPhase } from "./editPhase";
import { EVENT_TYPE_NAMES } from "./eventNames";
import {
  EVENT_CATEGORIES_KEY,
  eventListKey,
  eventPartKey,
  getEventCategories,
  getFloorPlan,
  saveBasicInformation,
  saveBookingSettings,
  uploadPoster,
  type BasicInformation,
  type EventPath,
  type EventType,
  type EventWizard,
} from "./eventSetupApi";
import { LockedField } from "./LockedField";
import { PosterField } from "./PosterField";
import { describeSeatLimit } from "./seatLimit";
import { StepSection } from "./SetupFrame";
import { useChangeNotice } from "./useChangeNotice";
import { summarizeZones, totalSeatsOf } from "./zoneSummary";

/** 칸에 붙여 보일 서버의 거절 */
const FIELD_OF_CODE = {
  VENUE_CHANGE_NEEDS_ADMIN_APPROVAL: "venueName",
  EVENT_PASSWORD_REQUIRED: "newPassword",
  EVENT_GENRE_NAME_REQUIRED: "genreName",
};

type SettingsFormProps = { path: EventPath; wizard: EventWizard; phase: Exclude<EditPhase, "draft"> };

/** 기본 정보와 판매 설정. 포스터는 고르는 순간, 나머지는 [변경 저장]을 누를 때 저장한다 */
export function SettingsForm({ path, wizard, phase }: SettingsFormProps) {
  const queryClient = useQueryClient();
  const showToast = useToast();
  const [basic, setBasic] = useState(() => toBasicForm(wizard));
  const [booking, setBooking] = useState(() => toBookingForm(wizard.bookingSettings));
  const { saveWithNotice, dialog: changeNoticeDialog } = useChangeNotice();
  const editable = phase === "waiting" || phase === "open";

  function keep(saved: EventWizard) {
    queryClient.setQueryData(eventPartKey(path, "wizard"), saved);
    void queryClient.invalidateQueries({ queryKey: eventListKey(path.organizerId) });
  }

  const basicChanged = !isSame(basic, toBasicForm(wizard));
  const bookingChanged = !isSame(booking, toBookingForm(wizard.bookingSettings));

  const { submit, pending, fieldErrors, formError } = useSubmit(
    async () => {
      if (basicChanged) {
        const saved = await saveWithNotice((notice) => saveBasicInformation(path, toBasicInformation(basic), notice));
        setBasic(toBasicForm(saved));
        keep(saved);
      }
      if (bookingChanged) {
        const saved = await saveBookingSettings(path, toBookingSettings(booking));
        setBooking(toBookingForm(saved.bookingSettings));
        keep(saved);
      }
      showToast("저장했습니다", "success");
    },
    { fieldOfCode: FIELD_OF_CODE },
  );
  const posterUpload = useAction(async (poster: Blob) => {
    keep(await saveWithNotice((notice) => uploadPoster(path, poster, notice)));
    showToast("포스터를 바꿨습니다", "success");
  });

  return (
    <>
      <form
        noValidate
        className="flex flex-col gap-xl"
        onSubmit={(event) => {
          event.preventDefault();
          void submit();
        }}
      >
        <fieldset disabled={!editable} className="grid min-w-0 items-start gap-3xl lg:grid-cols-2 lg:gap-xl">
          <BasicFields
            path={path}
            form={basic}
            phase={phase}
            fieldErrors={fieldErrors}
            posterUrl={wizard.posterUrl}
            onChange={(patch) => setBasic({ ...basic, ...patch })}
            onPickPoster={posterUpload.run}
          />
          <BookingFields
            path={path}
            form={booking}
            saved={wizard.bookingSettings}
            phase={phase}
            fieldErrors={fieldErrors}
            onChange={(patch) => setBooking({ ...booking, ...patch })}
          />
        </fieldset>
        <FormError error={formError} />
        {editable && (
          <div className="flex flex-wrap items-center justify-between gap-md">
            <p className="text-caption text-text-secondary">저장하면 바뀐 칸만 적용되고, 이력이 남는 칸은 바뀌기 전 내용이 함께 보관됩니다.</p>
            <Button type="submit" size="medium" pending={pending} disabled={!basicChanged && !bookingChanged}>
              변경 저장
            </Button>
          </div>
        )}
      </form>
      {changeNoticeDialog}
    </>
  );
}

type BasicFieldsProps = {
  path: EventPath;
  form: BasicInformation;
  phase: SettingsFormProps["phase"];
  fieldErrors: Readonly<Record<string, string>>;
  posterUrl?: string | null;
  onChange: (patch: Partial<BasicInformation>) => void;
  onPickPoster: (poster: Blob) => void;
};

function BasicFields({ path, form, phase, fieldErrors, posterUrl, onChange, onPickPoster }: BasicFieldsProps) {
  const categories = useQuery({ queryKey: EVENT_CATEGORIES_KEY, queryFn: getEventCategories, staleTime: Infinity });
  const isOpen = phase === "open";

  const field = (name: Exclude<keyof BasicInformation, "type">, helper?: string) => ({
    name,
    value: form[name] ?? "",
    error: fieldErrors[name],
    // 예매가 열린 뒤의 조건은 그때만 알린다
    helper: isOpen ? helper : undefined,
    onChange: (event: { target: { value: string } }) => onChange({ [name]: event.target.value }),
  });

  return (
    <StepSection title="기본 정보">
      {phase === "waiting" ? (
        <Select
          size="medium"
          label="유형"
          value={form.type}
          options={Object.entries(EVENT_TYPE_NAMES).map(([value, label]) => ({ value, label }))}
          onChange={(event) => onChange({ type: event.target.value as EventType, categoryName: "", genreName: "" })}
        />
      ) : (
        <LockedField
          label="유형"
          value={EVENT_TYPE_NAMES[form.type]}
          reason={isOpen ? "예매가 열리면 바꿀 수 없습니다 — 목록 필터와 관객 화면의 이름이 바뀌는 분류입니다" : undefined}
        />
      )}
      <Select
        size="medium"
        label="카테고리"
        placeholder="카테고리 선택"
        options={categoryNamesOf(form.type, categories.data).map((name) => ({ value: name, label: name }))}
        {...field("categoryName", "판매 중에도 바꿀 수 있습니다")}
      />
      {isOtherCategory(form, categories.data) && <TextField size="medium" label="장르명" maxLength={20} {...field("genreName")} />}
      <PosterField posterUrl={posterUrl} locked={phase === "closed" || phase === "past"} onPick={onPickPoster} />
      <TextField size="medium" label="제목" maxLength={100} {...field("title", "바꾸면 이력이 남고, 예매자에게 알릴지 묻습니다")} />
      <TextArea label="소개" {...field("introduction", "바꾼 이력이 남습니다. 크게 고치면 예매자에게 알릴지 묻습니다")} />
      {phase === "waiting" ? (
        <>
          <TextField size="medium" label="공연장 이름" {...field("venueName")} />
          <TextField size="medium" label="주소" {...field("venueAddress")} />
        </>
      ) : (
        <div>
          <LockedField
            label="장소"
            value={`${form.venueName} · ${form.venueAddress}`}
            reason={isOpen ? "혼자 바꿀 수 없습니다 — 관리자 승인 · 예매자 전원 알림 · 그 표는 공제 면제" : undefined}
          />
          {isOpen && (
            <ButtonLink href={venueChangePage(path)} variant="tertiary" size="medium">
              장소 변경 신청
            </ButtonLink>
          )}
        </div>
      )}
      <TextField size="medium" label="상세 안내 (선택)" {...field("venueDetails", "판매 중에도 바꿀 수 있습니다. 바꾼 이력이 남습니다")} />
      <TextField size="medium" label="지도 링크 (선택)" inputMode="url" {...field("mapLink", "장소는 그대로이고 링크만 바뀝니다. 바꾼 이력이 남습니다")} />
      <TextField size="medium" label="공개용 연락처 (선택)" {...field("publicContact", "행사 페이지에 보입니다. 바꾼 이력이 남습니다")} />
    </StepSection>
  );
}

type BookingFieldsProps = {
  path: EventPath;
  form: BookingForm;
  saved: EventWizard["bookingSettings"];
  phase: SettingsFormProps["phase"];
  fieldErrors: Readonly<Record<string, string>>;
  onChange: (patch: Partial<BookingForm>) => void;
};

function BookingFields({ path, form, saved, phase, fieldErrors, onChange }: BookingFieldsProps) {
  const floorPlan = useQuery({ queryKey: eventPartKey(path, "floor-plan"), queryFn: () => getFloorPlan(path) });
  const isOpen = phase === "open";
  const seatLimit = describeSeatLimit(Number(form.maxSeats), floorPlan.data ? totalSeatsOf(summarizeZones(floorPlan.data)) : 0);
  const whenOpen = (text: string) => (isOpen ? text : undefined);

  return (
    <div className="flex min-w-0 flex-col gap-3xl">
      <StepSection title="판매 설정">
        <div className="grid items-start gap-md md:grid-cols-2">
          <Select
            size="medium"
            label="공개 수준"
            value={form.visibility}
            helper={VISIBILITIES.find(({ value }) => value === form.visibility)?.description}
            options={VISIBILITIES}
            onChange={(event) => onChange({ visibility: event.target.value as BookingForm["visibility"] })}
          />
          {form.visibility === "PASSWORD_PROTECTED" && (
            <TextField
              size="medium"
              label={saved.passwordSet ? "새 암호" : "암호"}
              autoComplete="off"
              helper={saved.passwordSet ? "바꿀 때만 적어 주세요" : "관객에게 링크와 함께 알려 주세요"}
              value={form.newPassword}
              error={fieldErrors.newPassword}
              onChange={(event) => onChange({ newPassword: event.target.value })}
            />
          )}
        </div>
        <div className="grid items-start gap-md md:grid-cols-2">
          {phase === "waiting" ? (
            <TextField
              size="medium"
              type="datetime-local"
              label="예매 오픈"
              value={form.opensAt}
              error={fieldErrors.bookingOpensAt}
              onChange={(event) => onChange({ opensAt: event.target.value })}
            />
          ) : (
            <LockedField
              label="예매 오픈"
              value={saved.bookingOpensAt ? `${formatMonthDayWeekday(saved.bookingOpensAt)} ${formatTime(saved.bookingOpensAt)}` : "판매를 시작한 순간"}
              reason={whenOpen("이미 열렸습니다")}
            />
          )}
          <Select
            size="medium"
            label="예매 종료 (회차마다)"
            helper={whenOpen("바꿀 수 있습니다")}
            error={fieldErrors.bookingCloseLeadMinutes}
            value={form.bookingCloseLeadMinutes}
            options={leadOptions(form.bookingCloseLeadMinutes)}
            onChange={(event) => onChange({ bookingCloseLeadMinutes: Number(event.target.value) })}
          />
          <TextField
            size="medium"
            type="number"
            min={1}
            label="한 번에 고를 수 있는 좌석"
            helper={[seatLimit.text, whenOpen("바꾸면 새 예매부터 적용")].filter(Boolean).join(" · ")}
            value={form.maxSeats}
            error={fieldErrors.maxSeatsPerSelection}
            onChange={(event) => onChange({ maxSeats: event.target.value })}
          />
          <Select
            size="medium"
            label="회차 선택"
            helper={whenOpen("바꾸면 새 예매부터 적용")}
            error={fieldErrors.sessionChoice}
            value={form.sessionChoice}
            options={SESSION_CHOICES}
            onChange={(event) => onChange({ sessionChoice: event.target.value as BookingForm["sessionChoice"] })}
          />
          <Select
            size="medium"
            label="1인 총 매수를 세는 기준"
            value={form.ticketBasis}
            options={TICKET_BASES}
            onChange={(event) =>
              onChange({ ticketBasis: event.target.value as BookingForm["ticketBasis"], maxTickets: form.maxTickets || DEFAULT_TICKET_LIMIT })
            }
          />
          {form.ticketBasis !== "UNLIMITED" && (
            <TextField
              size="medium"
              type="number"
              min={1}
              label="1인 총 매수"
              helper={whenOpen("바꾸면 새 예매부터 · 이미 산 표도 셉니다")}
              value={form.maxTickets}
              error={fieldErrors["ticketsPerPersonLimit.maxTickets"]}
              onChange={(event) => onChange({ maxTickets: event.target.value })}
            />
          )}
        </div>
        <div className="flex items-center justify-between gap-md">
          <div className="flex flex-col gap-3xs">
            <p className="text-label-medium text-text-primary">재입장 허용</p>
            <p className="text-caption text-text-secondary">
              {isOpen ? reentryGuide(saved.reentryAllowed) : "켜면 같은 QR로 여러 번 입장할 수 있습니다"}
            </p>
          </div>
          <Switch
            label="재입장 허용"
            checked={form.reentryAllowed}
            disabled={phase !== "waiting" && (!isOpen || saved.reentryAllowed)}
            onCheckedChange={(reentryAllowed) => onChange({ reentryAllowed })}
          />
        </div>
        <div className="grid items-start gap-md md:grid-cols-2">
          <Select
            size="medium"
            label="검표 시작"
            helper={whenOpen("바꿀 수 있습니다")}
            error={fieldErrors.checkinOpenLeadMinutes}
            value={form.checkinOpenLeadMinutes}
            options={leadOptions(form.checkinOpenLeadMinutes)}
            onChange={(event) => onChange({ checkinOpenLeadMinutes: Number(event.target.value) })}
          />
          {isOpen && !saved.minimumAge ? (
            <LockedField label="연령 제한" value="제한 없음" reason="새로 걸 수 없습니다 — 이미 산 분이 입구에서 막힙니다" />
          ) : (
            <Select
              size="medium"
              label="연령 제한"
              helper={whenOpen("낮추거나 없앨 수만 있습니다 — 올리면 산 분이 입구에서 막힙니다")}
              error={fieldErrors.minimumAge}
              value={form.minimumAge ?? ""}
              options={ageOptions(form.minimumAge, isOpen ? (saved.minimumAge ?? undefined) : undefined)}
              onChange={(event) => onChange({ minimumAge: event.target.value ? Number(event.target.value) : null })}
            />
          )}
        </div>
      </StepSection>
      <StepSection
        title="취소·환불 규정"
        description={
          phase === "waiting"
            ? "관객에게 유리한 쪽으로만 바꿀 수 있고, 예매가 열리면 고정됩니다."
            : "예매가 열려 고정됐습니다. 산 분마다 예매한 때의 규정이 따라갑니다."
        }
      >
        {phase === "waiting" ? (
          <CancellationPolicyField tiers={form.cancellationFeeTiers} onChange={(cancellationFeeTiers) => onChange({ cancellationFeeTiers })} />
        ) : (
          <LockedField
            label="적용 중인 규정"
            value={saved.cancellationPolicyStandard ? "소비자분쟁해결기준 그대로" : "기준보다 관객에게 유리하게 바꿈"}
          />
        )}
      </StepSection>
    </div>
  );
}

function reentryGuide(alreadyAllowed: boolean): string {
  return alreadyAllowed
    ? "켜져 있습니다. 이미 산 분이 다시 들어오지 못하게 되므로 끌 수 없습니다"
    : "켜기만 할 수 있습니다. 켠 뒤에는 끌 수 없습니다 — 이미 산 분이 다시 들어오지 못하게 되므로";
}

/** 비운 칸을 서버는 null로, 화면은 빈 글자로 둔다. 둘은 같은 값이다 */
function isSame(form: object, saved: object): boolean {
  const text = (value: object) => JSON.stringify(value, (_, part: unknown) => (part === "" ? null : part));
  return text(form) === text(saved);
}
