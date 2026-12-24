"use client";

import { useQuery } from "@tanstack/react-query";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { Card } from "@/shared/layout/Card";
import { QueryView } from "@/shared/layout/QueryView";
import { areAllFilled, textOf } from "@/shared/lib/fieldValues";
import { useSubmit } from "@/shared/lib/useSubmit";
import { staffPage } from "@/shared/navigation/organizerPages";
import { getMyProfile, MY_PROFILE_KEY } from "@/shared/organizer/myProfileApi";
import { Button, ButtonLink } from "@/shared/ui/Button";
import { Form } from "@/shared/ui/Form";
import { FormError } from "@/shared/ui/FormError";
import { PageHeader } from "@/shared/ui/PageHeader";
import { TextArea } from "@/shared/ui/TextArea";
import { TextField } from "@/shared/ui/TextField";
import { useToast } from "@/shared/ui/Toast";
import { getStaff, staffKey, submitOwnershipClaim } from "./staffApi";

/** 소유자 이전 신청 — 소유자와 연락이 끊겼을 때 운영자가 관리자에게 낸다(docs/01 "소유자 넘기기") */
export function OwnershipClaimForm({ organizerId }: { organizerId: number }) {
  const router = useRouter();
  const showToast = useToast();
  const staff = useQuery({ queryKey: staffKey(organizerId), queryFn: () => getStaff(organizerId) });
  const me = useQuery({ queryKey: MY_PROFILE_KEY, queryFn: getMyProfile });
  const [filled, setFilled] = useState(false);
  const { submit, pending, fieldErrors, formError } = useSubmit(async (values: FormData) => {
    // 서버는 사유 한 칸으로 받는다. 마지막으로 연락된 때는 관리자가 맨 먼저 보게 앞에 적는다
    await submitOwnershipClaim(organizerId, `마지막으로 연락된 때: ${textOf(values, "lastContact").trim()}\n${textOf(values, "reason").trim()}`);
    showToast("신청했습니다. 관리자가 확인한 뒤 메일로 알려 드립니다", "success");
    router.push(staffPage(organizerId));
  });

  return (
    <>
      <PageHeader
        title="소유자 이전 신청"
        breadcrumb={<Link href={staffPage(organizerId)}>운영진</Link>}
        description="소유자와 연락이 끊겼을 때 관리자에게 신청합니다"
      />
      <QueryView query={staff}>
        {({ members }) => (
          <div className="max-w-[640px]">
            <Card>
              <Form
                onSubmit={submit}
                onValuesChange={(values) => setFilled(areAllFilled(values, ["lastContact", "reason"]))}
                fieldErrors={fieldErrors}
                className="flex flex-col gap-md"
              >
                <TextField
                  size="medium"
                  label="지금 소유자"
                  disabled
                  value={members.find((member) => member.role === "OWNER")?.nickname ?? ""}
                />
                <TextField size="medium" label="새 소유자" disabled value={me.data ? `${me.data.nickname} (나)` : ""} />
                <TextField
                  size="medium"
                  label="마지막으로 연락된 때"
                  name="lastContact"
                  autoComplete="off"
                  maxLength={50}
                  placeholder="2026년 1월쯤"
                />
                <TextArea
                  label="사유"
                  name="reason"
                  placeholder="어떻게 연락해 봤는지, 왜 넘겨받아야 하는지 적어 주세요"
                  helper="관리자가 주최자 신청 때 받은 연락처로 확인합니다"
                  error={fieldErrors.reason}
                />
                <FormError error={formError} />
                <div className="flex justify-end gap-xs">
                  <ButtonLink href={staffPage(organizerId)} variant="secondary" size="medium">
                    취소
                  </ButtonLink>
                  <Button type="submit" size="medium" pending={pending} disabled={!filled}>
                    신청
                  </Button>
                </div>
              </Form>
            </Card>
          </div>
        )}
      </QueryView>
    </>
  );
}
