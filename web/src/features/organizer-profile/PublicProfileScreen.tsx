"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { Card } from "@/shared/layout/Card";
import { QueryView } from "@/shared/layout/QueryView";
import { textOf } from "@/shared/lib/fieldValues";
import { withScheme } from "@/shared/lib/links";
import { useSubmit } from "@/shared/lib/useSubmit";
import { organizerPageHref } from "@/shared/organizer/publicPages";
import { Button, ButtonLink } from "@/shared/ui/Button";
import { Form } from "@/shared/ui/Form";
import { FormError } from "@/shared/ui/FormError";
import { PageHeader } from "@/shared/ui/PageHeader";
import { TextArea } from "@/shared/ui/TextArea";
import { useToast } from "@/shared/ui/Toast";
import { LogoField } from "./LogoField";
import { changePublicProfile, getPublicProfile, publicProfileKey, type OrganizerPublicProfile } from "./profileApi";

/** 주최자 공개 정보 — 주최자 페이지에 보이는 로고 · 소개 · SNS. 운영진 누구나 고친다(docs/13) */
export function PublicProfileScreen({ organizerId }: { organizerId: number }) {
  const profile = useQuery({ queryKey: publicProfileKey(organizerId), queryFn: () => getPublicProfile(organizerId) });

  return (
    <>
      <PageHeader
        title="주최자 공개 정보"
        description="주최자 페이지에 보이는 내용입니다"
        actions={
          <ButtonLink href={organizerPageHref(organizerId)} target="_blank" variant="secondary" size="medium">
            주최자 페이지 보기
          </ButtonLink>
        }
      />
      <QueryView query={profile}>{(data) => <PublicProfileForm profile={data} />}</QueryView>
    </>
  );
}

function PublicProfileForm({ profile }: { profile: OrganizerPublicProfile }) {
  const { organizerId } = profile;
  const queryClient = useQueryClient();
  const showToast = useToast();
  const [links, setLinks] = useState<string[]>([]);
  const { submit, pending, fieldErrors, formError } = useSubmit(async (values: FormData) => {
    const saved = await changePublicProfile(organizerId, {
      introduction: textOf(values, "introduction"),
      snsLinks: linesOf(values).map(withScheme),
    });
    queryClient.setQueryData(publicProfileKey(organizerId), saved);
    showToast("저장했습니다", "success");
  });
  const wrongLinks = Object.keys(fieldErrors)
    .map((field) => links[Number(/^snsLinks\[(\d+)]/.exec(field)?.[1] ?? NaN)])
    .filter(Boolean);

  return (
    <div className="max-w-[640px]">
      <Card>
        <LogoField profile={profile} />
        <Form
          onSubmit={(values) => {
            setLinks(linesOf(values));
            submit(values);
          }}
          fieldErrors={fieldErrors}
          className="flex flex-col gap-md"
        >
          <TextArea
            label="소개"
            name="introduction"
            defaultValue={profile.introduction ?? ""}
            helper="주최자 페이지 맨 위에 보입니다. 비워 둬도 됩니다."
            error={fieldErrors.introduction}
          />
          <TextArea
            label="SNS 링크"
            name="snsLinks"
            defaultValue={profile.snsLinks.join("\n")}
            placeholder="instagram.com/…"
            helper="한 줄에 하나씩 적습니다. 심사 때 낸 SNS 링크와 따로 관리됩니다. 비워 둬도 됩니다."
            error={wrongLinks.length > 0 ? `주소를 확인해 주세요: ${wrongLinks.join(", ")}` : undefined}
          />
          <FormError error={formError} />
          <div className="flex justify-end">
            <Button type="submit" size="medium" pending={pending}>
              저장
            </Button>
          </div>
        </Form>
      </Card>
    </div>
  );
}

/** 한 줄에 하나씩 적은 링크. 빈 줄은 보내지 않는다 */
function linesOf(values: FormData): string[] {
  return textOf(values, "snsLinks")
    .split("\n")
    .map((line) => line.trim())
    .filter((line) => line !== "");
}
