"use client";

import { useQuery } from "@tanstack/react-query";
import { CalendarCheck } from "lucide-react";
import type { ReactNode } from "react";
import { QueryView } from "@/shared/layout/QueryView";
import { eventSettingsPage } from "@/shared/navigation/organizerPages";
import { ButtonLink } from "@/shared/ui/Button";
import { EmptyState } from "@/shared/ui/EmptyState";
import { BasicStep } from "./BasicStep";
import { BookingStep } from "./BookingStep";
import { EntranceStep } from "./EntranceStep";
import { editPhaseOf, type EditPhase } from "./editPhase";
import { eventPartKey, getEventWizard, type EventPath, type EventWizard } from "./eventSetupApi";
import { PricingStep } from "./PricingStep";
import { ReviewStep } from "./ReviewStep";
import { ScheduleStep } from "./ScheduleStep";
import { SeatMapStep } from "./SeatMapStep";
import { NEW_EVENT_ID, type SetupStep } from "./setupSteps";

export type StepProps = { path: EventPath; wizard: EventWizard };

const STEPS: Record<SetupStep, (props: StepProps) => ReactNode> = {
  BASIC_INFORMATION: BasicStep,
  SCHEDULE: ScheduleStep,
  SEATING: SeatMapStep,
  PRICING: PricingStep,
  BOOKING_SETTINGS: BookingStep,
  ENTRANCES_AND_CHECKIN_ACCOUNTS: EntranceStep,
  REVIEW: ReviewStep,
};

/** 판매를 시작한 뒤에도 이 화면에서 고치는 단계. 나머지는 설정과 검표 탭에서 고친다 */
const EDITED_HERE: Record<EditPhase, readonly SetupStep[]> = {
  draft: Object.keys(STEPS) as SetupStep[],
  waiting: ["SCHEDULE", "SEATING", "PRICING"],
  open: ["SCHEDULE", "SEATING", "PRICING"],
  closed: ["SCHEDULE"],
  past: [],
};

type EventSetupProps = { organizerId: string; eventId: string; step: SetupStep };

/** 행사 만들기의 한 단계. 판매를 시작한 행사는 같은 화면을 하나씩 열어 고친다 */
export function EventSetup({ organizerId, eventId, step }: EventSetupProps) {
  if (eventId === NEW_EVENT_ID) {
    return <BasicStep path={{ organizerId: Number(organizerId) }} />;
  }
  return <SavedEventSetup path={{ organizerId: Number(organizerId), eventId: Number(eventId) }} step={step} />;
}

function SavedEventSetup({ path, step }: { path: EventPath; step: EventSetupProps["step"] }) {
  const wizard = useQuery({ queryKey: eventPartKey(path, "wizard"), queryFn: () => getEventWizard(path) });
  const Step = STEPS[step];

  return (
    <QueryView query={wizard}>
      {(data) => 
        EDITED_HERE[editPhaseOf(data)].includes(step) ? <Step path={path} wizard={data} /> : <EditedElsewhere path={path} />
      }
    </QueryView>
  );
}

/** 판매를 시작하면 더는 만드는 중이 아니다 */
function EditedElsewhere({ path }: { path: EventPath }) {
  return (
    <main className="flex min-h-dvh items-center justify-center">
      <EmptyState
        icon={CalendarCheck}
        title="판매를 시작한 행사입니다"
        description="고칠 수 있는 것은 행사의 설정에 모여 있습니다."
        action={
          <ButtonLink href={eventSettingsPage(path.organizerId, path.eventId)} variant="secondary" size="medium">
            설정으로 가기
          </ButtonLink>
        }
      />
    </main>
  );
}
