"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import Link from "next/link";
import { useState } from "react";
import { Card } from "@/shared/layout/Card";
import { QueryView } from "@/shared/layout/QueryView";
import { textOf } from "@/shared/lib/fieldValues";
import { useSubmit } from "@/shared/lib/useSubmit";
import { leaveTo } from "@/shared/navigation/leaveTo";
import { getMyProfile, MY_PROFILE_KEY, type MyProfile } from "@/shared/organizer/myProfileApi";
import { NicknameField } from "@/shared/organizer/NicknameField";
import { getOrganizerHome, ORGANIZER_HOME_KEY } from "@/shared/organizer/organizerHomeApi";
import { recentFirst, yearsOf, type Participation } from "@/shared/organizer/participation";
import { organizerPageHref, staffProfileHref } from "@/shared/organizer/publicPages";
import { STAFF_ROLE_NAMES } from "@/shared/organizer/staffRole";
import { Badge } from "@/shared/ui/Badge";
import { Button, ButtonLink } from "@/shared/ui/Button";
import { Form } from "@/shared/ui/Form";
import { FormDialog } from "@/shared/ui/FormDialog";
import { FormError } from "@/shared/ui/FormError";
import { PageHeader } from "@/shared/ui/PageHeader";
import { Table, TableCell, TableRow } from "@/shared/ui/Table";
import { TextField } from "@/shared/ui/TextField";
import { useToast } from "@/shared/ui/Toast";
import { changeMyProfile, getMyParticipations, withdraw } from "./profileApi";

/** 내 프로필 — 닉네임과 한 줄 소개. 이름과 이메일은 어디에도 공개하지 않는다(docs/13) */
export function MyProfileScreen() {
  const profile = useQuery({ queryKey: MY_PROFILE_KEY, queryFn: getMyProfile });

  return (
    <div className="w-full max-w-[720px]">
      <PageHeader title="내 프로필" description="공개 페이지에는 닉네임과 소개, 참여한 주최자만 보입니다" />
      <QueryView query={profile}>
        {(data) => (
          <div className="flex flex-col gap-xl">
            <ProfileForm profile={data} />
            <Participations staffAccountId={data.staffAccountId} />
            <Withdrawal />
          </div>
        )}
      </QueryView>
    </div>
  );
}

function ProfileForm({ profile }: { profile: MyProfile }) {
  const queryClient = useQueryClient();
  const showToast = useToast();
  const { submit, pending, fieldErrors, formError } = useSubmit(
    async (values: FormData) => {
      const saved = await changeMyProfile({ nickname: textOf(values, "nickname"), introduction: textOf(values, "introduction") });
      queryClient.setQueryData(MY_PROFILE_KEY, saved);
      showToast("저장했습니다", "success");
    },
    { fieldOfCode: { STAFF_NICKNAME_ALREADY_TAKEN: "nickname" } },
  );

  return (
    <Card>
      <Form onSubmit={submit} fieldErrors={fieldErrors} className="flex flex-col gap-md">
        <NicknameField size="medium" defaultValue={profile.nickname} error={fieldErrors.nickname} />
        <TextField
          size="medium"
          label="한 줄 소개"
          name="introduction"
          autoComplete="off"
          defaultValue={profile.introduction ?? ""}
          helper="비워 둬도 됩니다 · 50자 이하"
          error={fieldErrors.introduction}
        />
        <FormError error={formError} />
        <div className="flex flex-wrap justify-end gap-xs">
          <ButtonLink href={staffProfileHref(profile.staffAccountId)} target="_blank" variant="secondary" size="medium">
            공개 페이지 보기
          </ButtonLink>
          <Button type="submit" size="medium" pending={pending}>
            저장
          </Button>
        </div>
      </Form>
    </Card>
  );
}

/** 참여한 주최자. 아직 어디에도 소속된 적이 없으면 공개 프로필이 없어 아무것도 그리지 않는다 */
function Participations({ staffAccountId }: { staffAccountId: number }) {
  const participations = useQuery({
    queryKey: [...MY_PROFILE_KEY, "participations"],
    queryFn: () => getMyParticipations(staffAccountId),
    retry: false,
  });

  if (!participations.data?.length) {
    return null;
  }
  return (
    <Table label="참여한 주최자" columns={[{ label: "참여한 주최자", width: "min-w-[160px]" }, { label: "역할", width: "w-[120px]" }, { label: "기간", width: "w-[140px]" }]}>
      {participations.data.toSorted(recentFirst).map((participation) => (
        <ParticipationRow key={`${participation.organizerId} ${participation.startedAt}`} participation={participation} />
      ))}
    </Table>
  );
}

function ParticipationRow({ participation }: { participation: Participation }) {
  return (
    <TableRow>
      <TableCell primary>
        <span className="flex flex-wrap items-center gap-xs">
          <Link href={organizerPageHref(participation.organizerId)} className="hover:underline">
            {participation.organizerName}
          </Link>
          {participation.activityEnded && <Badge>활동 종료</Badge>}
        </span>
      </TableCell>
      <TableCell>{STAFF_ROLE_NAMES[participation.role]}</TableCell>
      <TableCell>{yearsOf(participation)}</TableCell>
    </TableRow>
  );
}

/** 운영진 로그인 없애기. 소유자면 먼저 넘기거나 닫아야 한다(docs/01 "탈퇴와 주최자 닫기") */
function Withdrawal() {
  const home = useQuery({ queryKey: ORGANIZER_HOME_KEY, queryFn: getOrganizerHome });
  const [open, setOpen] = useState(false);
  const owned = home.data?.affiliations.filter((affiliation) => affiliation.role === "OWNER") ?? [];

  return (
    <Card>
      <div className="flex flex-wrap items-center justify-between gap-md">
        <div className="flex min-w-[200px] flex-1 flex-col gap-2xs">
          <h2 className="text-heading-small text-text-primary">주최자 로그인 탈퇴</h2>
          <p className="text-body-small text-text-secondary">
            {owned.length > 0
              ? `${owned.map((organizer) => organizer.organizerName).join(", ")}의 소유자입니다. 먼저 소유자를 넘기거나 주최자를 닫아야 합니다.`
              : "이름과 이메일은 바로 지우고, 닉네임과 함께한 이력은 남습니다. 관객 계정은 그대로입니다."}
          </p>
        </div>
        <Button variant="secondary" size="medium" disabled={!home.data || owned.length > 0} onClick={() => setOpen(true)}>
          탈퇴
        </Button>
      </div>
      {open && (
        <FormDialog
          title="주최자 로그인을 탈퇴할까요?"
          submitLabel="탈퇴하기"
          submitVariant="danger"
          onSubmit={async () => {
            await withdraw();
            await leaveTo("/organizer/login");
          }}
          onClose={() => setOpen(false)}
        >
          {() => <p>운영자로 있던 주최자에서 모두 빠지고 바로 로그아웃됩니다. 되돌릴 수 없지만, 같은 이메일로 다시 가입할 수 있습니다.</p>}
        </FormDialog>
      )}
    </Card>
  );
}
