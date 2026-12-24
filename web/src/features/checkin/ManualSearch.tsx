"use client";

import { DoorOpen } from "lucide-react";
import { useState } from "react";
import { ApiError, SERVER_FAILED_MESSAGE } from "@/shared/api/ApiError";
import { digitsOf, formatDigitsInput, PHONE_NUMBER_FORMAT } from "@/shared/lib/digits";
import { textOf } from "@/shared/lib/fieldValues";
import { useSubmit } from "@/shared/lib/useSubmit";
import { BottomAction, NarrowPage } from "@/shared/layout/NarrowPage";
import { CHECKIN_PAGE } from "@/shared/navigation/checkinPages";
import { Badge } from "@/shared/ui/Badge";
import { Banner, type BannerTone } from "@/shared/ui/Banner";
import { Button } from "@/shared/ui/Button";
import { Form } from "@/shared/ui/Form";
import { FormError } from "@/shared/ui/FormError";
import { TextField } from "@/shared/ui/TextField";
import { enterFoundTicket, searchTickets, type CheckinDesk, type FoundTicket, type ManualSearchResult } from "./checkinApi";
import { CheckinResult, type ShownResult } from "./CheckinResult";
import { EntranceChosen } from "./DeskView";
import { playSignal } from "./signalFeedback";
import { TicketlessEntryDialog } from "./TicketlessEntryDialog";
import { useSoundSetting } from "./useSoundSetting";

const STEP_TONES: Record<ManualSearchResult["step"], BannerTone> = {
  FOUND: "success",
  SEVERAL_PEOPLE: "warning",
  NOT_FOUND_BY_NAME: "info",
  NOT_FOUND: "danger",
};

/** 수동 검색 — 이름과 뒷 4자리로 찾고, 못 찾았을 때만 전화번호 전체를 묻는다. 찾은 사람의 이름은 보이지 않는다 */
export function ManualSearch() {
  const [round, setRound] = useState(0);
  return (
    <NarrowPage title="수동 검색" backHref={CHECKIN_PAGE}>
      <EntranceChosen>{(desk) => <SearchRound key={round} desk={desk} onRestart={() => setRound(round + 1)} />}</EntranceChosen>
    </NarrowPage>
  );
}

function SearchRound({ desk, onRestart }: { desk: CheckinDesk; onRestart: () => void }) {
  const [found, setFound] = useState<ManualSearchResult>();
  const [who, setWho] = useState("");
  const [enteringWithoutTicket, setEnteringWithoutTicket] = useState(false);

  const { submit, pending, fieldErrors, formError } = useSubmit(async (values: FormData) => {
    const name = textOf(values, "name").trim();
    const lastFourDigits = textOf(values, "lastFourDigits");
    const phoneNumber = digitsOf(textOf(values, "phoneNumber"));
    setFound(await searchTickets({ name, lastFourDigits, phoneNumber: phoneNumber || undefined }));
    setWho(phoneNumber ? "전화번호 전체로" : `${name} · ${lastFourDigits}로`);
  });

  if (found?.step === "FOUND") {
    return <FoundTickets tickets={found.tickets} who={who} onRestart={onRestart} />;
  }

  const notFound = found?.step === "NOT_FOUND";
  const [title, ...rest] = (found?.message ?? "").split(/(?<=\.) /);
  return (
    <Form onSubmit={submit} fieldErrors={fieldErrors} className="flex flex-1 flex-col gap-md">
      <div className="grid grid-cols-2 gap-xs">
        <TextField label="이름" name="name" autoComplete="off" autoFocus error={fieldErrors.name} />
        <TextField
          label="연락처 뒷 4자리"
          name="lastFourDigits"
          inputMode="numeric"
          autoComplete="off"
          maxLength={4}
          error={fieldErrors.lastFourDigits}
        />
      </div>
      {found && (
        <Banner tone={STEP_TONES[found.step]} title={title}>
          {rest.join(" ")}
        </Banner>
      )}
      {found?.asksPhoneNumber && (
        <TextField
          label="전화번호 전체"
          name="phoneNumber"
          type="tel"
          inputMode="numeric"
          autoComplete="off"
          autoFocus
          placeholder="010-0000-0000"
          onInput={(event) => formatDigitsInput(event.currentTarget, PHONE_NUMBER_FORMAT)}
          error={fieldErrors.phoneNumber ?? fieldErrors.phoneNumberValid}
        />
      )}
      <BottomAction>
        <FormError error={formError} />
        {notFound && desk.staff && (
          <Button fullWidth leadingIcon={<DoorOpen aria-hidden className="size-icon-md" />} onClick={() => setEnteringWithoutTicket(true)}>
            티켓 없이 입장 처리
          </Button>
        )}
        <Button type="submit" variant={notFound && desk.staff ? "secondary" : "primary"} fullWidth pending={pending}>
          {found ? "다시 찾기" : "찾기"}
        </Button>
        {notFound && (
          <Button variant="tertiary" fullWidth onClick={onRestart}>
            처음부터 다시 찾기
          </Button>
        )}
      </BottomAction>
      {enteringWithoutTicket && (
        <TicketlessEntryDialog desk={desk} initialReason="NOT_FOUND" onClose={() => setEnteringWithoutTicket(false)} />
      )}
    </Form>
  );
}

type Shown = { ticketId: number; result: ShownResult };

/** 찾은 한 사람의 표 전부. 한 장씩 처리한다 */
function FoundTickets({ tickets, who, onRestart }: { tickets: FoundTicket[]; who: string; onRestart: () => void }) {
  const [soundOn] = useSoundSetting();
  const [enteredIds, setEnteredIds] = useState(() => tickets.filter(({ entered }) => entered).map(({ ticketId }) => ticketId));
  const [enteringId, setEnteringId] = useState<number>();
  const [shown, setShown] = useState<Shown>();

  async function enter(ticketId: number, force: boolean) {
    setEnteringId(ticketId);
    let result: ShownResult;
    try {
      result = await enterFoundTicket(ticketId, force);
      if (result.signal !== "BLOCK") {
        setEnteredIds((entered) => [...entered, ticketId]);
      }
    } catch (caught) {
      const message = caught instanceof ApiError ? caught.message : SERVER_FAILED_MESSAGE;
      result = { signal: "BLOCK", title: "확인하지 못했습니다", message, canForce: false };
    }
    setEnteringId(undefined);
    setShown({ ticketId, result });
    playSignal(result.signal, soundOn);
  }

  return (
    <div className="flex flex-1 flex-col gap-md">
      <p className="text-body-small text-text-secondary">{who} 찾았습니다</p>
      <section aria-label="찾은 티켓" className="flex flex-col gap-md rounded-lg bg-bg-subtle p-md">
        <p className="text-caption text-text-secondary">티켓 {tickets.length}장 · 이름은 표시하지 않습니다</p>
        <ul className="flex flex-col gap-lg">
          {tickets.map(({ ticketId, ticketNumber, headline, detail }) => {
            const entered = enteredIds.includes(ticketId);
            return (
              <li key={ticketId} className="flex items-center justify-between gap-sm">
                <div className="min-w-0">
                  <p className="text-heading-small text-text-primary">{headline}</p>
                  <p className="text-caption text-text-secondary">{detail}</p>
                  <p className="font-mono text-caption text-text-secondary">{ticketNumber}</p>
                </div>
                <div className="flex shrink-0 flex-col items-end gap-2xs">
                  {entered && <Badge tone="success">입장함</Badge>}
                  <Button
                    size="medium"
                    variant={entered ? "tertiary" : "primary"}
                    pending={enteringId === ticketId}
                    disabled={enteringId !== undefined && enteringId !== ticketId}
                    aria-label={`${ticketNumber} 입장 처리`}
                    onClick={() => enter(ticketId, false)}
                  >
                    입장 처리
                  </Button>
                </div>
              </li>
            );
          })}
        </ul>
      </section>
      {tickets.length > 1 && (
        <Banner title="앞에 온 사람 수만큼 한 장씩">이 사람의 표 전부가 나옵니다. 지금 들어오는 사람 수만큼만 입장 처리하세요.</Banner>
      )}
      <BottomAction>
        <Button variant="secondary" fullWidth onClick={onRestart}>
          다른 사람 찾기
        </Button>
      </BottomAction>
      {shown && (
        <div className="fixed inset-0 z-20 flex flex-col bg-bg-surface">
          <CheckinResult
            result={shown.result}
            forcing={enteringId !== undefined}
            onForce={() => enter(shown.ticketId, true)}
          />
          <div className="shrink-0 px-lg pt-sm pb-lg">
            <Button variant="secondary" fullWidth autoFocus onClick={() => setShown(undefined)}>
              {tickets.length > 1 ? "찾은 티켓으로 돌아가기" : "확인"}
            </Button>
          </div>
        </div>
      )}
    </div>
  );
}
