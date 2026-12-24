"use client";

import { useMutation } from "@tanstack/react-query";
import { SearchX } from "lucide-react";
import Link from "next/link";
import { Card } from "@/shared/layout/Card";
import { FactBox } from "@/shared/layout/FactBox";
import { formatPastDate } from "@/shared/lib/koreanTime";
import { useSubmit } from "@/shared/lib/useSubmit";
import { organizerDossierPage } from "@/shared/navigation/adminPages";
import { STAFF_ROLE_NAMES } from "@/shared/organizer/staffRole";
import { Badge } from "@/shared/ui/Badge";
import { ConfirmedButton } from "@/shared/ui/ConfirmedButton";
import { EmptyState } from "@/shared/ui/EmptyState";
import { FormError } from "@/shared/ui/FormError";
import { PageHeader } from "@/shared/ui/PageHeader";
import { SummaryRow } from "@/shared/ui/SummaryRow";
import { Table, TableCell, TableRow } from "@/shared/ui/Table";
import { useToast } from "@/shared/ui/Toast";
import { findStaff, resetIntroduction, resetNickname, type FoundStaff } from "./directoryApi";
import { organizerStatusOf } from "./organizerStatus";
import { SearchForm } from "./SearchForm";

const COLUMNS = [{ label: "주최자" }, { label: "역할", width: "w-[120px]" }, { label: "기간", width: "w-[240px]" }];

/** 운영진 찾기 — 어느 주최자에서 활동했는지 보고, 부적절한 닉네임과 소개를 지운다 */
export function StaffSearch() {
  const search = useMutation({ mutationFn: findStaff });
  return (
    <>
      <PageHeader title="운영진 찾기" description="닉네임이나 이메일로 찾습니다" />
      <div className="flex flex-col gap-xl">
        <SearchForm
          label="닉네임 또는 이메일"
          pending={search.isPending}
          error={search.error?.message}
          onSearch={(keyword) => search.mutate(keyword)}
        />
        {search.data === null && (
          <EmptyState icon={SearchX} title="운영진을 찾지 못했습니다" description="닉네임이나 이메일 전체가 맞는지 확인해 주세요." />
        )}
        {search.data && (
          <StaffView key={search.data.staffAccountId} staff={search.data} onReset={(changed) => search.mutateAsync(changed)} />
        )}
      </div>
    </>
  );
}

function StaffView({ staff, onReset }: { staff: FoundStaff; onReset: (keyword: string) => Promise<unknown> }) {
  const { staffAccountId, nickname, email, introduction, affiliations } = staff;
  const showToast = useToast();
  const { submit, pending, formError } = useSubmit(async (target: "nickname" | "introduction") => {
    await (target === "nickname" ? resetNickname(staffAccountId) : resetIntroduction(staffAccountId));
    // 닉네임이 바뀌므로 이메일로 다시 찾는다
    await onReset(email ?? nickname);
    showToast(target === "nickname" ? "닉네임을 랜덤 닉네임으로 바꿨습니다" : "소개를 비웠습니다", "success");
  });

  return (
    <>
      <div className="max-w-[640px]">
        <Card title={nickname}>
          <FactBox>
            <SummaryRow label="이메일" wrap>
              {email ?? "탈퇴한 운영진"}
            </SummaryRow>
            <SummaryRow label="한 줄 소개" wrap>
              {introduction || "없음"}
            </SummaryRow>
          </FactBox>
          <FormError error={formError} />
          {email && (
            <div className="flex flex-wrap justify-end gap-xs">
              {introduction && (
                <ConfirmedButton
                  label="소개 초기화"
                  title="한 줄 소개를 비울까요?"
                  variant="secondary"
                  pending={pending}
                  onConfirm={() => submit("introduction")}
                >
                  본인에게 이메일로 알립니다.
                </ConfirmedButton>
              )}
              <ConfirmedButton
                label="닉네임 초기화"
                title="닉네임을 랜덤 닉네임으로 바꿀까요?"
                variant="secondary"
                pending={pending}
                onConfirm={() => submit("nickname")}
              >
                본인에게 이메일로 알립니다.
              </ConfirmedButton>
            </div>
          )}
        </Card>
      </div>
      {affiliations.length === 0 ? (
        <p className="text-body-medium text-text-secondary">활동한 주최자가 없습니다.</p>
      ) : (
        <Table label="활동한 주최자" columns={COLUMNS}>
          {affiliations.map(({ organizerId, organizerName, organizerStatus, role, startedOn, endedOn }) => (
            <TableRow key={`${organizerId}-${startedOn}-${role}`}>
              <TableCell primary caption={organizerStatus !== "ACTIVE" && organizerStatusOf({ status: organizerStatus }).name}>
                <Link href={organizerDossierPage(organizerId)} className="hover:underline">
                  {organizerName}
                </Link>
              </TableCell>
              <TableCell>
                <Badge tone={role === "OWNER" ? "brand" : "neutral"}>{STAFF_ROLE_NAMES[role]}</Badge>
              </TableCell>
              <TableCell>
                {formatPastDate(startedOn)} – {endedOn && formatPastDate(endedOn)}
              </TableCell>
            </TableRow>
          ))}
        </Table>
      )}
    </>
  );
}
