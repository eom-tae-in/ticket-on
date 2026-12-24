"use client";

import { useQuery } from "@tanstack/react-query";
import { EventConsoleFrame } from "@/shared/layout/EventConsoleFrame";
import { Banner } from "@/shared/ui/Banner";
import { DeletionSection } from "./DeletionSection";
import { editPhaseOf, type EditPhase } from "./editPhase";
import { eventPartKey, getEventWizard, type EventPath } from "./eventSetupApi";
import { SettingsForm } from "./SettingsForm";
import { StructureSection } from "./StructureSection";

const GUIDES: Record<Exclude<EditPhase, "draft">, { title: string; text: string }> = {
  waiting: {
    title: "아직 예매가 열리지 않은 행사입니다",
    text: "모두 고칠 수 있습니다. 다만 초대권을 발권했으면 장소를 바꿀 수 없고, 초대권이 걸린 좌석과 회차는 옮기거나 지울 수 없습니다.",
  },
  open: {
    title: "판매 중인 행사입니다",
    text: "이미 산 분의 조건은 관객에게 유리한 쪽으로만 바꿀 수 있습니다. 잠긴 칸은 이유를 칸 아래에 적어 두었습니다.",
  },
  closed: { title: "판매가 끝난 행사입니다", text: "입구와 검표 계정, 비어 있는 회차 종료 시각만 고칠 수 있습니다." },
  past: { title: "지난 행사입니다", text: "더는 고칠 수 없습니다. 내 행사에서 복제하면 새 행사로 만들 수 있습니다." },
};

/** 설정 — 판매를 시작한 행사에서 고칠 수 있는 것과 잠긴 것을 한 화면에 보인다 */
export function SettingsTab({ event: path }: { event: EventPath }) {
  const event = useQuery({ queryKey: eventPartKey(path, "wizard"), queryFn: () => getEventWizard(path) });
  const phase = event.data && editPhaseOf(event.data);

  return (
    <EventConsoleFrame event={path} tab="settings">
      {event.data && phase && phase !== "draft" && (
        <div className="flex flex-col gap-3xl">
          <Banner title={GUIDES[phase].title}>{GUIDES[phase].text}</Banner>
          {/* 예매가 열리는 순간 고칠 수 있는 칸이 바뀐다. 그때 처음부터 다시 그린다 */}
          <SettingsForm key={phase} path={path} wizard={event.data} phase={phase} />
          <StructureSection path={path} phase={phase} />
          <DeletionSection path={path} title={event.data.basicInformation.title} />
        </div>
      )}
    </EventConsoleFrame>
  );
}
