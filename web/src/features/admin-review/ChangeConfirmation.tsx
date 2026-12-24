"use client";

import { useQuery } from "@tanstack/react-query";
import { Card } from "@/shared/layout/Card";
import { FactBox } from "@/shared/layout/FactBox";
import { QueryView } from "@/shared/layout/QueryView";
import { organizerDossierPage } from "@/shared/navigation/adminPages";
import { ButtonLink } from "@/shared/ui/Button";
import { SummaryRow } from "@/shared/ui/SummaryRow";
import { changeKey, confirmChange, getChangeToConfirm, type ChangeKind, type ChangeToConfirm } from "./adminReviewApi";
import { TaskDecision } from "./TaskDecision";
import { formatMoment, Outcome, TaskFrame } from "./TaskFrame";
import { useFinishTask } from "./useFinishTask";

const KINDS: Record<ChangeKind, { name: string; before: string; after: string; changedBy: string; confirmation: string }> = {
  "organizer-name-change": {
    name: "주최자명 변경 확인",
    before: "이전 이름",
    after: "새 이름",
    changedBy: "바꾼 사람",
    confirmation: "다른 단체로 오해할 이름이 아닙니다",
  },
  "ownership-change": {
    name: "소유자 변경 확인",
    before: "이전 소유자",
    after: "새 소유자",
    changedBy: "넘긴 사람",
    confirmation: "소유자가 바뀐 것을 확인했습니다",
  },
};

/** 주최자가 이미 바꾼 것을 뒤에 확인한다. 되돌리는 일이 아니라 문제가 있으면 주최자 상세에서 정지한다 */
export function ChangeConfirmation({ kind, changeId }: { kind: ChangeKind; changeId: number }) {
  const change = useQuery({ queryKey: changeKey(kind, changeId), queryFn: () => getChangeToConfirm(kind, changeId) });
  return <QueryView query={change}>{(data) => <ConfirmationView kind={kind} changeId={changeId} change={data} />}</QueryView>;
}

function ConfirmationView({ kind, changeId, change }: { kind: ChangeKind; changeId: number; change: ChangeToConfirm }) {
  const finish = useFinishTask(changeKey(kind, changeId));
  const { name, before, after, changedBy, confirmation } = KINDS[kind];
  const dossier = (
    <ButtonLink href={organizerDossierPage(change.organizerId)} variant="secondary" size="medium">
      주최자 상세 보기
    </ButtonLink>
  );

  return (
    <TaskFrame name={name} description={change.organizerName}>
      {change.confirmedAt && <Outcome done title="확인한 변경입니다" at={change.confirmedAt} />}
      <Card>
        <FactBox>
          <SummaryRow label={before} wrap>
            {change.before}
          </SummaryRow>
          <SummaryRow label={after} wrap>
            {change.after}
          </SummaryRow>
          <SummaryRow label={changedBy}>{change.changedBy}</SummaryRow>
          <SummaryRow label="바꾼 날">{formatMoment(change.changedAt)}</SummaryRow>
        </FactBox>
        {change.confirmedAt ? (
          <div className="flex justify-end">{dossier}</div>
        ) : (
          <TaskDecision
            confirmation={confirmation}
            approveLabel="확인 완료"
            onApprove={async () => {
              await confirmChange(kind, changeId);
              await finish("확인했습니다");
            }}
            secondary={dossier}
          />
        )}
      </Card>
    </TaskFrame>
  );
}
