"use client";

import { useMutation } from "@tanstack/react-query";
import { SearchX } from "lucide-react";
import { useState } from "react";
import { Card } from "@/shared/layout/Card";
import { FactBox } from "@/shared/layout/FactBox";
import { textOf } from "@/shared/lib/fieldValues";
import { formatPastDate } from "@/shared/lib/koreanTime";
import { formatNumber } from "@/shared/lib/money";
import { useSubmit } from "@/shared/lib/useSubmit";
import { Badge } from "@/shared/ui/Badge";
import { Button } from "@/shared/ui/Button";
import { ConfirmedButton } from "@/shared/ui/ConfirmedButton";
import { EmptyState } from "@/shared/ui/EmptyState";
import { FormDialog } from "@/shared/ui/FormDialog";
import { FormError } from "@/shared/ui/FormError";
import { PageHeader } from "@/shared/ui/PageHeader";
import { SummaryRow } from "@/shared/ui/SummaryRow";
import { TextArea } from "@/shared/ui/TextArea";
import { useToast } from "@/shared/ui/Toast";
import { findAudience, liftAudienceSuspension, suspendAudience, type FoundAudience } from "./directoryApi";
import { SearchForm } from "./SearchForm";

const PROVIDERS: Record<FoundAudience["linkedProviders"][number], string> = { KAKAO: "카카오", GOOGLE: "구글" };

/** 사용자 찾기 — 관객 한 명을 찾아 이용을 정지하거나 푼다 */
export function UserSearch() {
  const search = useMutation({ mutationFn: findAudience });
  return (
    <>
      <PageHeader title="사용자 찾기" description="이메일이나 전화번호로 찾습니다" />
      <div className="flex flex-col gap-xl">
        <SearchForm
          label="이메일 또는 전화번호"
          pending={search.isPending}
          error={search.error?.message}
          onSearch={(keyword) => search.mutate(keyword)}
        />
        {search.data === null && (
          <EmptyState icon={SearchX} title="사용자를 찾지 못했습니다" description="이메일이나 전화번호 전체가 맞는지 확인해 주세요." />
        )}
        {search.data && (
          <UserCard
            key={search.data.audienceAccountId}
            user={search.data}
            onChanged={async (email) => {
              await search.mutateAsync(email);
            }}
          />
        )}
      </div>
    </>
  );
}

function UserCard({ user, onChanged }: { user: FoundAudience; onChanged: (email: string) => Promise<void> }) {
  const { audienceAccountId, name, email, phoneNumber, signedUpOn, linkedProviders, recentReports, suspended, suspendable, suspensions } =
    user;
  const showToast = useToast();
  const [suspending, setSuspending] = useState(false);
  const lift = useSubmit(async () => {
    await liftAudienceSuspension(audienceAccountId);
    await onChanged(email);
    showToast(`${name} 님의 이용 정지를 풀었습니다`, "success");
  });

  return (
    <div className="max-w-[640px]">
      <Card title={name}>
        <FactBox>
          <SummaryRow label="이메일" wrap>
            {email}
          </SummaryRow>
          <SummaryRow label="휴대폰">{phoneNumber}</SummaryRow>
          <SummaryRow label="가입">
            {[formatPastDate(signedUpOn), ...linkedProviders.map((provider) => PROVIDERS[provider])].join(" · ")}
          </SummaryRow>
          <SummaryRow label="최근 신고">지난 30일 {formatNumber(recentReports)}건</SummaryRow>
          <SummaryRow label="상태">
            {suspended ? (
              <Badge tone="danger">이용 정지</Badge>
            ) : (
              <Badge tone={suspendable ? "success" : "neutral"}>{suspendable ? "이용 중" : "이메일 인증 전"}</Badge>
            )}
          </SummaryRow>
        </FactBox>
        {suspensions.length > 0 && (
          <section className="flex flex-col gap-xs">
            <h3 className="text-label-medium text-text-primary">정지 이력</h3>
            <ul className="flex flex-col gap-xs">
              {suspensions.map(({ reason, suspendedAt, liftedAt }) => (
                <li key={suspendedAt} className="text-body-small text-text-secondary">
                  {formatPastDate(suspendedAt)} – {liftedAt && formatPastDate(liftedAt)}
                  <span className="block break-words">{reason}</span>
                </li>
              ))}
            </ul>
          </section>
        )}
        <FormError error={lift.formError} />
        <div className="flex justify-end">
          {suspended ? (
            <ConfirmedButton
              label="정지 해제"
              title={`${name} 님의 이용 정지를 풀까요?`}
              variant="secondary"
              pending={lift.pending}
              onConfirm={() => lift.submit()}
            >
              다시 예매하고 신고할 수 있습니다.
            </ConfirmedButton>
          ) : (
            suspendable && (
              <Button variant="danger" size="medium" onClick={() => setSuspending(true)}>
                이용 정지
              </Button>
            )
          )}
        </div>
      </Card>
      {suspending && (
        <FormDialog
          title={`${name} 님을 이용 정지할까요?`}
          submitLabel="이용 정지"
          cancelLabel="닫기"
          submitVariant="danger"
          onClose={() => setSuspending(false)}
          onSubmit={async (values) => {
            await suspendAudience(audienceAccountId, textOf(values, "reason").trim());
            await onChanged(email);
            showToast(`${name} 님의 이용을 정지했습니다`, "success");
          }}
        >
          {(fieldErrors) => (
            <>
              <p>새 예매, 예매 변경, 신고가 막힙니다. 이미 산 표는 그대로 쓸 수 있습니다.</p>
              <TextArea name="reason" label="사유 (본인에게 이메일로 갑니다)" error={fieldErrors.reason} />
            </>
          )}
        </FormDialog>
      )}
    </div>
  );
}
