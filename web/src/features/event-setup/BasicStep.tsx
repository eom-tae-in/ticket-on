"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import { useRef, useState } from "react";
import { withScheme } from "@/shared/lib/links";
import { useAction } from "@/shared/lib/useAction";
import { Banner } from "@/shared/ui/Banner";
import { Chip } from "@/shared/ui/Chip";
import { FormError } from "@/shared/ui/FormError";
import { Select } from "@/shared/ui/Select";
import { TextArea } from "@/shared/ui/TextArea";
import { TextField } from "@/shared/ui/TextField";
import { useToast } from "@/shared/ui/Toast";
import { EVENT_TYPE_NAMES } from "./eventNames";
import {
  createEvent,
  EVENT_CATEGORIES_KEY,
  eventListKey,
  eventPartKey,
  getEventCategories,
  saveBasicInformation,
  uploadPoster,
  type BasicInformation,
  type EventType,
  type EventWizard,
} from "./eventSetupApi";
import { PosterField } from "./PosterField";
import { SetupFrame, StepSection, StepTitle } from "./SetupFrame";
import { useAutoSave } from "./useAutoSave";

const EMPTY: BasicInformation = {
  title: "",
  type: "PERFORMANCE",
  categoryName: "",
  genreName: "",
  introduction: "",
  venueName: "",
  venueAddress: "",
  venueDetails: "",
  mapLink: "",
  publicContact: "",
};
const REQUIRED = ["title", "categoryName", "introduction", "venueName", "venueAddress"] as const;

type BasicStepProps = {
  /** 아직 만들지 않은 행사면 행사 번호가 없다 */
  path: { organizerId: number; eventId?: number };
  wizard?: EventWizard;
};

/** 1단계 기본 정보. 새 행사는 이 단계를 저장할 때 만들어진다 */
export function BasicStep({ path: { organizerId, eventId }, wizard }: BasicStepProps) {
  const queryClient = useQueryClient();
  const showToast = useToast();
  const [information, setInformation] = useState<BasicInformation>(() => ({ ...EMPTY, ...wizard?.basicInformation }));
  const [poster, setPoster] = useState<Blob>();
  const savedEventId = useRef(eventId);
  const categories = useQuery({ queryKey: EVENT_CATEGORIES_KEY, queryFn: getEventCategories, staleTime: Infinity });

  function keep(saved: EventWizard) {
    savedEventId.current = saved.eventId;
    queryClient.setQueryData(eventPartKey(saved, "wizard"), saved);
    void queryClient.invalidateQueries({ queryKey: eventListKey(organizerId) });
  }

  const posterUpload = useAction(async (targetEventId: number, picked: Blob) => {
    keep(await uploadPoster({ organizerId, eventId: targetEventId }, picked));
    showToast("포스터를 올렸습니다", "success");
  });
  const { save, track, pending, fieldErrors, formError, clearFieldErrors } = useAutoSave<BasicInformation | null>(wizard ? information : null, async (values) => {
    if (!values) {
      return;
    }
    const body = { ...values, mapLink: values.mapLink?.trim() ? withScheme(values.mapLink.trim()) : null };
    if (savedEventId.current !== undefined) {
      keep(await saveBasicInformation({ organizerId, eventId: savedEventId.current }, body));
      return;
    }
    const created = await createEvent(organizerId, body);
    keep(created);
    if (poster) {
      await posterUpload.run(created.eventId, poster);
    }
  });

  const isUntouched = JSON.stringify(information) === JSON.stringify(EMPTY) && !poster;
  const isFilled = REQUIRED.every((name) => information[name].trim() !== "") && (!isOther(information) || !!information.genreName?.trim());

  function change(patch: Partial<BasicInformation>): BasicInformation {
    const changed = { ...information, ...patch };
    setInformation(changed);
    track(changed);
    clearFieldErrors(...Object.keys(patch));
    return changed;
  }

  /** 필수 칸을 다 채운 동안에만 바로바로 저장한다. 비어 있으면 단계를 옮길 때 서버가 어느 칸인지 알려 준다 */
  function saveWhileFilled() {
    if (savedEventId.current !== undefined && isFilled) {
      void save(information);
    }
  }

  function textField(name: Exclude<keyof BasicInformation, "type">) {
    return {
      name,
      value: information[name] ?? "",
      error: fieldErrors[name],
      onChange: (event: { target: { value: string } }) => change({ [name]: event.target.value }),
    };
  }

  function isOther({ categoryName }: BasicInformation): boolean {
    return categoryName !== "" && categoryName === categories.data?.otherCategoryName;
  }

  const categoryNames = [
    ...(categories.data?.types.find(({ type }) => type === information.type)?.categoryNames ?? []),
    ...(categories.data ? [categories.data.otherCategoryName] : []),
  ];

  return (
    <SetupFrame
      organizerId={organizerId}
      wizard={wizard}
      step="BASIC_INFORMATION"
      width="narrow"
      saving={pending || posterUpload.pending}
      nothingToSave={!wizard && isUntouched}
      onLeave={async () => ((await save(information)) ? savedEventId.current : undefined)}
      footnote="단계를 넘길 때마다 자동 저장됩니다 · 판매 시작 전 마지막 단계에서 한 번 더 검사합니다"
    >
      <div className="flex flex-col gap-3xl" onBlur={saveWhileFilled}>
        <StepTitle title="기본 정보">
          관객이 행사 상세에서 보는 내용입니다. 제목·소개·포스터와 장소 안내는 바꿀 때마다 이력이 남습니다.
        </StepTitle>
        <FormError error={formError} />
        <div className="flex flex-col gap-xl">
          <fieldset>
            <legend className="text-label-medium text-text-primary">유형</legend>
            <div className="flex gap-xs">
              {(Object.keys(EVENT_TYPE_NAMES) as EventType[]).map((type) => (
                <Chip
                  key={type}
                  selected={information.type === type}
                  onClick={() => information.type !== type && change({ type, categoryName: "", genreName: "" })}
                >
                  {EVENT_TYPE_NAMES[type]}
                </Chip>
              ))}
            </div>
          </fieldset>
          <TextField size="medium" label="제목" maxLength={100} {...textField("title")} />
          <div className="grid items-start gap-md md:grid-cols-2">
            <Select
              size="medium"
              label="카테고리"
              placeholder="카테고리 선택"
              options={categoryNames.map((name) => ({ value: name, label: name }))}
              {...textField("categoryName")}
            />
            {isOther(information) && (
              <TextField size="medium" label="장르명" maxLength={20} placeholder="낭독극" {...textField("genreName")} />
            )}
          </div>
          <PosterField
            posterUrl={wizard?.posterUrl}
            onPick={(picked) => {
              if (savedEventId.current === undefined) {
                setPoster(picked);
              } else {
                void posterUpload.run(savedEventId.current, picked);
              }
            }}
          />
        </div>
        <StepSection title="장소">
          <TextField size="medium" label="공연장 이름" {...textField("venueName")} />
          <TextField size="medium" label="주소" {...textField("venueAddress")} />
          <Banner tone="warning" title="예매가 열린 뒤에는 장소를 혼자 바꿀 수 없습니다">
            관리자 승인을 거쳐야 하고, 예매자 전원에게 알림이 가며 그 표는 언제 취소해도 공제가 없습니다. 신중히 입력해 주세요.
          </Banner>
          <TextField
            size="medium"
            label="상세 안내 (선택)"
            placeholder="예: 지하 1층 · 주차 불가"
            helper="찾아오는 길에 필요한 한 줄"
            {...textField("venueDetails")}
          />
          <TextField
            size="medium"
            label="지도 링크 (선택)"
            inputMode="url"
            placeholder="네이버·카카오 지도 주소"
            helper="주소를 누르면 이 링크로 엽니다"
            {...textField("mapLink")}
          />
          <TextField
            size="medium"
            label="공개용 연락처 (선택)"
            placeholder="전화번호 또는 이메일"
            helper="적으면 행사 페이지에 보입니다"
            {...textField("publicContact")}
          />
        </StepSection>
        <StepSection title="소개">
          <TextArea
            label="소개"
            placeholder="공연 소개를 적어 주세요"
            helper="판매 중에도 고칠 수 있습니다. 바꾼 이력은 남습니다."
            {...textField("introduction")}
          />
        </StepSection>
      </div>
    </SetupFrame>
  );
}
