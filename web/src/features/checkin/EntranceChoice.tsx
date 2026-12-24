"use client";

import { useQueryClient } from "@tanstack/react-query";
import { DoorClosed } from "lucide-react";
import { useRouter } from "next/navigation";
import { formatMonthDayWeekday, formatTime } from "@/shared/lib/koreanTime";
import { textOf } from "@/shared/lib/fieldValues";
import { useAction } from "@/shared/lib/useAction";
import { useSubmit } from "@/shared/lib/useSubmit";
import { BottomAction } from "@/shared/layout/NarrowPage";
import { CHECKIN_LOGIN_PAGE, CHECKIN_PAGE } from "@/shared/navigation/checkinPages";
import { leaveTo } from "@/shared/navigation/leaveTo";
import { Button } from "@/shared/ui/Button";
import { EmptyState } from "@/shared/ui/EmptyState";
import { Form } from "@/shared/ui/Form";
import { FormError } from "@/shared/ui/FormError";
import { RadioField } from "@/shared/ui/RadioField";
import { Switch } from "@/shared/ui/Switch";
import { TopAppBar } from "@/shared/ui/TopAppBar";
import { CHECKIN_DESK_KEY, chooseEntrance, logOutCheckin, type CheckinDesk } from "./checkinApi";
import { DeskView } from "./DeskView";
import { playSignal, unlockSound } from "./signalFeedback";
import { useSoundSetting } from "./useSoundSetting";

/** 입구 선택 — 이 기기가 어느 입구에서 검표하는지와 결과 소리 */
export function EntranceChoice() {
  return <DeskView>{(desk) => <LoadedEntranceChoice desk={desk} />}</DeskView>;
}

function LoadedEntranceChoice({ desk }: { desk: CheckinDesk }) {
  const router = useRouter();
  const queryClient = useQueryClient();
  const [soundOn, setSoundOn] = useSoundSetting();
  const { submit, pending, fieldErrors, formError } = useSubmit(async (values: FormData) => {
    // 누른 순간에만 소리를 허락받을 수 있다
    unlockSound();
    queryClient.setQueryData(CHECKIN_DESK_KEY, await chooseEntrance(Number(textOf(values, "entranceId"))));
    router.push(CHECKIN_PAGE);
  });
  const logOut = useAction(async () => {
    await logOutCheckin();
    await leaveTo(CHECKIN_LOGIN_PAGE);
  });
  const selected = desk.selectedEntranceId ?? desk.entrances[0]?.entranceId;

  return (
    <div className="flex min-h-dvh flex-col bg-bg-surface">
      <div className="mx-auto flex w-full max-w-[480px] flex-1 flex-col">
        <TopAppBar
          title="입구 선택"
          actions={
            !desk.staff && (
              <Button variant="tertiary" size="medium" pending={logOut.pending} onClick={() => logOut.run()}>
                로그아웃
              </Button>
            )
          }
        />
        <main className="flex flex-1 flex-col gap-md px-lg pt-xs pb-xl">
          <div className="flex flex-col gap-2xs">
            <h2 className="text-heading-small text-text-primary">{desk.eventTitle}</h2>
            <p className="text-body-small text-text-secondary">{sessionSummary(desk.session)}</p>
          </div>
          {desk.entrances.length === 0 ? (
            <EmptyState
              icon={DoorClosed}
              title="아직 입구가 없습니다"
              description="운영진이 주최 화면의 검표에서 입구를 만들면 고를 수 있습니다."
            />
          ) : (
            <Form onSubmit={submit} fieldErrors={fieldErrors} className="flex flex-1 flex-col gap-md">
              <fieldset>
                <legend className="pb-xs text-heading-small text-text-primary">이 기기는 어느 입구에서 검표하나요?</legend>
                {desk.entrances.map(({ entranceId, name }) => (
                  <RadioField key={entranceId} label={name} name="entranceId" value={entranceId} defaultChecked={entranceId === selected} />
                ))}
              </fieldset>
              <p className="text-body-small text-text-secondary">중간에 바꿀 수 있습니다. 바꾸기 전에 찍은 건 이전 입구로 기록됩니다.</p>
              <div className="flex items-center justify-between gap-md py-xs">
                <div className="flex flex-col gap-3xs">
                  <p className="text-body-large text-text-primary">결과 소리</p>
                  <p className="text-caption text-text-secondary">통과·경고·차단을 서로 다른 소리로 알립니다. 이 기기에만 적용됩니다.</p>
                </div>
                <Switch
                  label="결과 소리"
                  checked={soundOn}
                  onCheckedChange={(on) => {
                    setSoundOn(on);
                    if (on) {
                      playSignal("PASS", true);
                    }
                  }}
                />
              </div>
              <BottomAction>
                <FormError error={formError} />
                <Button type="submit" fullWidth pending={pending}>
                  스캔 시작
                </Button>
              </BottomAction>
            </Form>
          )}
        </main>
      </div>
    </div>
  );
}

/** 8/29 (토) 2일차 · 시작 19:00 · 검표는 18:00부터 */
function sessionSummary(session: CheckinDesk["session"]): string {
  if (!session) {
    return "아직 회차가 없습니다.";
  }
  const { date, startTime, dayNumber, dayCount, checkinOpensAt } = session;
  return [
    dayCount > 1 ? `${formatMonthDayWeekday(date)} ${dayNumber}일차` : formatMonthDayWeekday(date),
    startTime && `시작 ${startTime}`,
    `검표는 ${formatTime(checkinOpensAt)}부터`,
  ]
    .filter(Boolean)
    .join(" · ");
}
