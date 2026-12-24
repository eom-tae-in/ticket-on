"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import { Lock } from "lucide-react";
import { useState } from "react";
import { Card } from "@/shared/layout/Card";
import { QueryView } from "@/shared/layout/QueryView";
import { textOf } from "@/shared/lib/fieldValues";
import { useSubmit } from "@/shared/lib/useSubmit";
import { Button } from "@/shared/ui/Button";
import { EmptyState } from "@/shared/ui/EmptyState";
import { Form } from "@/shared/ui/Form";
import { FormError } from "@/shared/ui/FormError";
import { PageHeader } from "@/shared/ui/PageHeader";
import { TextField } from "@/shared/ui/TextField";
import { useToast } from "@/shared/ui/Toast";
import { BusinessCard, SettlementAccountCard } from "./BusinessDetailsCards";
import { ClosingCard } from "./ClosingCard";
import { getOrganizerHome, ORGANIZER_HOME_KEY, type Affiliation } from "./organizerApi";
import { businessDetailsKey, getBusinessDetails, renameOrganizer } from "./settingsApi";

/** 주최자 정보 · 정산 계좌 — 소유자만 본다(docs/13) */
export function OrganizerSettings({ organizerId }: { organizerId: number }) {
  const home = useQuery({ queryKey: ORGANIZER_HOME_KEY, queryFn: getOrganizerHome });

  return (
    <>
      <PageHeader title="주최자 정보 · 정산 계좌" description="소유자만 볼 수 있는 화면입니다" />
      <QueryView query={home}>
        {(data) => {
          const affiliation = data.affiliations.find((candidate) => candidate.organizerId === organizerId);
          return affiliation?.role === "OWNER" ? (
            <Settings organizer={affiliation} />
          ) : (
            <EmptyState icon={Lock} title="소유자만 볼 수 있습니다" description="정산 계좌와 주최자 정보는 소유자에게 문의해 주세요." />
          );
        }}
      </QueryView>
    </>
  );
}

function Settings({ organizer }: { organizer: Affiliation }) {
  const { organizerId } = organizer;
  const details = useQuery({ queryKey: businessDetailsKey(organizerId), queryFn: () => getBusinessDetails(organizerId) });

  return (
    <div className="flex max-w-[720px] flex-col gap-xl">
      <NameCard organizer={organizer} />
      <QueryView query={details}>
        {(data) => (
          <>
            <BusinessCard details={data} />
            <SettlementAccountCard details={data} />
          </>
        )}
      </QueryView>
      <ClosingCard organizer={organizer} />
    </div>
  );
}

function NameCard({ organizer: { organizerId, organizerName } }: { organizer: Affiliation }) {
  const queryClient = useQueryClient();
  const showToast = useToast();
  const [name, setName] = useState(organizerName);
  const { submit, pending, fieldErrors, formError } = useSubmit(async (values: FormData) => {
    const saved = await renameOrganizer(organizerId, textOf(values, "name"));
    await queryClient.invalidateQueries({ queryKey: ORGANIZER_HOME_KEY });
    showToast(`주최자명을 ${saved}(으)로 바꿨습니다`, "success");
  });

  return (
    <Card title="주최자명">
      <Form onSubmit={submit} fieldErrors={fieldErrors} className="flex flex-col gap-md">
        <TextField
          size="medium"
          label="이름"
          name="name"
          autoComplete="off"
          value={name}
          onChange={(event) => setName(event.target.value)}
          helper="바꾸면 바로 적용되고 이력이 남습니다. 운영진 전원과 관리자에게 알림이 갑니다."
          error={fieldErrors.name}
          beside={
            <Button type="submit" size="medium" pending={pending} disabled={name.trim() === "" || name.trim() === organizerName}>
              이름 바꾸기
            </Button>
          }
        />
        <FormError error={formError} />
      </Form>
    </Card>
  );
}
