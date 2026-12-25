"use client";

import { DoorOpen, ScanLine, Search } from "lucide-react";
import { useCallback, useState, useSyncExternalStore } from "react";
import { ApiError, SERVER_FAILED_MESSAGE } from "@/shared/api/ApiError";
import { classNames } from "@/shared/lib/classNames";
import { CHECKIN_SEARCH_PAGE } from "@/shared/navigation/checkinPages";
import { Button, ButtonLink } from "@/shared/ui/Button";
import { scanTicket, type CheckinDesk } from "./checkinApi";
import { CheckinHeader } from "./CheckinHeader";
import { CheckinResult, type ShownResult } from "./CheckinResult";
import { EntranceChosen } from "./DeskView";
import { QrCamera } from "./QrCamera";
import { createReadFilter } from "./repeatedReads";
import { playSignal } from "./signalFeedback";
import { TicketlessEntryDialog } from "./TicketlessEntryDialog";
import { useKeepAwake } from "./useKeepAwake";
import { useSoundSetting } from "./useSoundSetting";

/** 스캔 화면. 휴대폰은 결과가 화면을 채우고, 태블릿은 카메라를 켜 둔 채 아래에 결과를 보인다 */
export function ScanDesk() {
  return <EntranceChosen>{(desk) => <LoadedScanDesk desk={desk} />}</EntranceChosen>;
}

type Scanned = { qrText: string; result: ShownResult };

function LoadedScanDesk({ desk }: { desk: CheckinDesk }) {
  const wide = useWideScreen();
  const [soundOn] = useSoundSetting();
  const [reads] = useState(createReadFilter);
  const [scanned, setScanned] = useState<Scanned>();
  const [sending, setSending] = useState(false);
  const [enteringWithoutTicket, setEnteringWithoutTicket] = useState(false);
  useKeepAwake();
  // 휴대폰은 결과를 닫아야 다음을 찍는다. 태블릿은 결과를 보는 동안에도 찍는다
  const covered = !wide && scanned !== undefined;

  async function send(qrText: string, force: boolean) {
    setSending(true);
    try {
      show(qrText, await scanTicket(qrText, force));
    } catch (caught) {
      reads.forget();
      show(qrText, {
        signal: "BLOCK",
        title: "확인하지 못했습니다",
        message: caught instanceof ApiError ? caught.message : SERVER_FAILED_MESSAGE,
        canForce: false,
      });
    } finally {
      setSending(false);
    }
  }

  function show(qrText: string, result: ShownResult) {
    setScanned({ qrText, result });
    playSignal(result.signal, soundOn);
  }

  function read(qrText: string) {
    if (reads.isNew(qrText) && !sending && !covered && !enteringWithoutTicket) {
      void send(qrText, false);
    }
  }

  const next = () => setScanned(undefined);
  const passed = scanned?.result.signal === "PASS";

  return (
    <>
      <div data-theme={wide || covered ? undefined : "dark"} className="relative flex min-h-dvh flex-col bg-bg-surface md:h-dvh">
        <CheckinHeader desk={desk} />
        <main className="flex flex-1 flex-col md:min-h-[480px] md:landscape:min-h-0 md:landscape:flex-row">
          <QrCamera
            onRead={read}
            covered={covered}
            guide={wide && scanned ? "카메라는 계속 켜져 있습니다. 결과를 보는 동안 다음 QR을 대세요." : "QR을 사각형 안에 맞춰 주세요"}
            className={classNames(!covered && "min-h-[240px] flex-1")}
          />
          {scanned && (
            // 통과했을 때만 화면 아무 데나 눌러 넘긴다. 경고와 차단은 읽고 넘기게 버튼을 둔다
            <div className="flex flex-1 flex-col" onClick={passed && !wide ? next : undefined}>
              <CheckinResult
                result={scanned.result}
                hint={passed ? (wide ? "다음 QR을 대면 바로 바뀝니다" : "화면을 누르면 다음 스캔") : undefined}
                forcing={sending}
                onForce={() => send(scanned.qrText, true)}
              />
            </div>
          )}
        </main>
        {covered ? (
          <div className="shrink-0 px-lg pt-sm pb-lg">
            <Button variant="secondary" fullWidth leadingIcon={<ScanLine aria-hidden className="size-icon-md" />} onClick={next}>
              다음 스캔
            </Button>
          </div>
        ) : (
          <section aria-label="다른 방법으로 입장 처리" className="flex shrink-0 flex-col gap-xs rounded-t-lg bg-bg-surface px-lg pt-md pb-lg md:flex-row md:gap-md md:px-2xl md:pb-xl">
            <ButtonLink href={CHECKIN_SEARCH_PAGE} fullWidth leadingIcon={<Search aria-hidden className="size-icon-md" />}>
              수동 검색
            </ButtonLink>
            {desk.staff && (
              <Button
                variant="secondary"
                fullWidth
                leadingIcon={<DoorOpen aria-hidden className="size-icon-md" />}
                onClick={() => {
                  setScanned(undefined);
                  setEnteringWithoutTicket(true);
                }}
              >
                티켓 없이 입장 처리
              </Button>
            )}
            <p className="text-center text-caption text-text-secondary md:hidden">
              폰이 꺼졌거나 QR이 안 읽히면 이름 + 연락처 뒷 4자리로 찾습니다.
            </p>
          </section>
        )}
      </div>
      {enteringWithoutTicket && <TicketlessEntryDialog desk={desk} onClose={() => setEnteringWithoutTicket(false)} />}
    </>
  );
}

const WIDE = "(min-width: 768px)";

/** 태블릿 너비인지 */
function useWideScreen(): boolean {
  const subscribe = useCallback((onChange: () => void) => {
    const query = window.matchMedia(WIDE);
    query.addEventListener("change", onChange);
    return () => query.removeEventListener("change", onChange);
  }, []);
  return useSyncExternalStore(
    subscribe,
    () => window.matchMedia(WIDE).matches,
    () => false,
  );
}
