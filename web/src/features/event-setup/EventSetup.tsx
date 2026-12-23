"use client";

import { useQuery } from "@tanstack/react-query";
import { CalendarCheck } from "lucide-react";
import type { ReactNode } from "react";
import { QueryView } from "@/shared/layout/QueryView";
import { eventsPage } from "@/shared/navigation/organizerPages";
import { ButtonLink } from "@/shared/ui/Button";
import { EmptyState } from "@/shared/ui/EmptyState";
import { BasicStep } from "./BasicStep";
import { BookingStep } from "./BookingStep";
import { EntranceStep } from "./EntranceStep";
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

type EventSetupProps = { organizerId: string; eventId: string; step: SetupStep };

/** 행사 만들기의 한 단계 */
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
      {(data) => (data.status === "DRAFT" ? <Step path={path} wizard={data} /> : <SalesAlreadyStarted organizerId={path.organizerId} />)}
    </QueryView>
  );
}

/** 판매를 시작하면 더는 만드는 중이 아니다 */
function SalesAlreadyStarted({ organizerId }: { organizerId: number }) {
  return (
    <main className="flex min-h-dvh items-center justify-center">
      <EmptyState
        icon={CalendarCheck}
        title="판매를 시작한 행사입니다"
        description="작성 중인 행사만 이 화면에서 고칩니다."
        action={
          <ButtonLink href={eventsPage(organizerId)} variant="secondary" size="medium">
            내 행사로 가기
          </ButtonLink>
        }
      />
    </main>
  );
}
