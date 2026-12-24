"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { useIsSuperAdmin } from "@/shared/admin/useAdminAccount";
import { Card } from "@/shared/layout/Card";
import { QueryView } from "@/shared/layout/QueryView";
import { formatPastDate } from "@/shared/lib/koreanTime";
import { useSubmit } from "@/shared/lib/useSubmit";
import { Banner } from "@/shared/ui/Banner";
import { Button } from "@/shared/ui/Button";
import { ConfirmedButton } from "@/shared/ui/ConfirmedButton";
import { FormError } from "@/shared/ui/FormError";
import { RadioField } from "@/shared/ui/RadioField";
import { RadioGroup } from "@/shared/ui/RadioGroup";
import { useToast } from "@/shared/ui/Toast";
import {
  getOrganizerSuspension,
  liftOrganizerSuspension,
  ORGANIZERS_KEY,
  type OrganizerListItem,
  type OrganizerSuspension,
  type SuspensionStage,
} from "./directoryApi";
import { SuspendDialog } from "./SuspendDialog";
import { stageIndexOf, SUSPENSION_STAGES } from "./suspensionStages";

type SuspensionPanelProps = { organizerId: number; status: OrganizerListItem["status"] };

/** 주최자 정지 — 단계를 고르거나 해제한다 (docs/01 "정지 4단계") */
export function SuspensionPanel({ organizerId, status }: SuspensionPanelProps) {
  const suspension = useQuery({
    queryKey: [...ORGANIZERS_KEY, organizerId, "suspension"],
    queryFn: () => getOrganizerSuspension(organizerId),
  });
  return (
    <Card title="정지 단계">
      <QueryView query={suspension}>
        {(data) => (
          <>
            <CurrentSuspension suspension={data} />
            {status === "ACTIVE" ? (
              <StageChoice suspension={data} />
            ) : (
              !data.current && <p className="text-body-medium text-text-secondary">활동 중인 주최자만 정지할 수 있습니다.</p>
            )}
            <PastSuspensions past={data.past} />
          </>
        )}
      </QueryView>
    </Card>
  );
}

function CurrentSuspension({ suspension: { organizerId, organizerName, current } }: { suspension: OrganizerSuspension }) {
  const refresh = useRefreshOrganizers();
  const showToast = useToast();
  const { submit, pending, formError } = useSubmit(async () => {
    await liftOrganizerSuspension(organizerId);
    await refresh();
    showToast("정지를 해제했습니다", "success");
  });
  if (!current) {
    return null;
  }
  return (
    <>
      <Banner tone="warning" title={`${SUSPENSION_STAGES[stageIndexOf(current.stage)].name} · ${formatPastDate(current.suspendedAt)}부터`}>
        사유: {current.reason}
      </Banner>
      <FormError error={formError} />
      {current.stage !== "PERMANENT" && (
        <ConfirmedButton
          label="정지 해제"
          title={`${organizerName}의 정지를 해제할까요?`}
          variant="secondary"
          pending={pending}
          onConfirm={() => submit()}
        >
          새 행사를 만들고 판매를 시작할 수 있게 됩니다. 멈춘 판매는 저절로 열리지 않고 주최자가 재개합니다.
          {current.stage === "FULL_REFUND" && " 이미 나간 환불은 되돌릴 수 없습니다."}
        </ConfirmedButton>
      )}
    </>
  );
}

function StageChoice({ suspension }: { suspension: OrganizerSuspension }) {
  const superAdmin = useIsSuperAdmin();
  const refresh = useRefreshOrganizers();
  const showToast = useToast();
  const [chosen, setChosen] = useState<SuspensionStage>();
  const [writing, setWriting] = useState(false);
  // 지금보다 낮은 단계로는 바꿀 수 없다. 낮추려면 해제한 뒤 다시 정지한다
  const lowest = suspension.current ? stageIndexOf(suspension.current.stage) : 0;

  return (
    <>
      <RadioGroup label={suspension.current ? "조치 더하기" : "정지하기"} stacked>
        {SUSPENSION_STAGES.slice(lowest).map(({ stage, name, description }) => (
          <RadioField
            key={stage}
            name="stage"
            label={name}
            description={stage === "PERMANENT" && !superAdmin ? `${description} · 최고 관리자만` : description}
            disabled={stage === "PERMANENT" && !superAdmin}
            checked={chosen === stage}
            onChange={() => setChosen(stage)}
          />
        ))}
      </RadioGroup>
      <Button size="medium" disabled={!chosen} onClick={() => setWriting(true)}>
        다음
      </Button>
      {writing && chosen && (
        <SuspendDialog
          stage={chosen}
          suspension={suspension}
          onClose={() => setWriting(false)}
          onSuspended={async () => {
            setChosen(undefined);
            await refresh();
            showToast(`${suspension.organizerName}에 정지 조치를 했습니다`, "success");
          }}
        />
      )}
    </>
  );
}

function PastSuspensions({ past }: Pick<OrganizerSuspension, "past">) {
  if (past.length === 0) {
    return null;
  }
  return (
    <section className="flex flex-col gap-xs border-t border-border-subtle pt-md">
      <h3 className="text-label-medium text-text-primary">지난 정지</h3>
      <ul className="flex flex-col gap-xs">
        {past.map(({ stage, reason, suspendedAt, endedAt }) => (
          <li key={suspendedAt} className="text-body-small text-text-secondary">
            {SUSPENSION_STAGES[stageIndexOf(stage)].name} · {formatPastDate(suspendedAt)} – {endedAt && formatPastDate(endedAt)}
            <span className="block break-words">{reason}</span>
          </li>
        ))}
      </ul>
    </section>
  );
}

/** 목록과 상세, 정지 화면을 다시 읽게 한다 */
function useRefreshOrganizers() {
  const queryClient = useQueryClient();
  return () => queryClient.invalidateQueries({ queryKey: ORGANIZERS_KEY });
}
