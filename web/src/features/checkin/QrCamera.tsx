"use client";

import { CameraOff } from "lucide-react";
import { useEffect, useEffectEvent, useRef, useState } from "react";
import { classNames } from "@/shared/lib/classNames";
import { Button } from "@/shared/ui/Button";

type QrCameraProps = {
  /** QR이 보일 때마다 부른다. 같은 QR도 여러 번 온다 */
  onRead: (text: string) => void;
  guide: string;
  /** 결과를 보는 동안 카메라를 켜 둔 채 가린다. 다시 켜기를 기다리지 않는다 */
  covered?: boolean;
  className?: string;
};

type CameraState = "starting" | "on" | "denied" | "failed";

const FAILURES = {
  denied: { title: "카메라를 쓸 수 없습니다", description: "브라우저 설정에서 이 사이트의 카메라를 허용한 뒤 다시 켜 주세요." },
  failed: { title: "카메라를 켜지 못했습니다", description: "다른 앱이 카메라를 쓰고 있는지 확인해 주세요. 그동안은 수동 검색으로 찾을 수 있습니다." },
};

/** 뒤 카메라로 QR을 읽는다 */
export function QrCamera({ onRead, guide, covered = false, className }: QrCameraProps) {
  const video = useRef<HTMLVideoElement>(null);
  const [camera, setCamera] = useState<CameraState>("starting");
  const [attempt, setAttempt] = useState(0);
  const read = useEffectEvent(onRead);

  useEffect(() => {
    let stopped = false;
    let stop: (() => void) | undefined;

    async function start() {
      try {
        const { BrowserQRCodeReader } = await import("@zxing/browser");
        const reader = new BrowserQRCodeReader(undefined, { delayBetweenScanAttempts: 100, delayBetweenScanSuccess: 200 });
        const controls = await reader.decodeFromConstraints(
          { audio: false, video: { facingMode: "environment", width: { ideal: 1280 }, height: { ideal: 720 } } },
          video.current ?? undefined,
          (result) => {
            if (result && !stopped) {
              read(result.getText());
            }
          },
        );
        stop = () => controls.stop();
        if (stopped) {
          stop();
        } else {
          setCamera("on");
        }
      } catch (caught) {
        if (!stopped) {
          setCamera(caught instanceof DOMException && caught.name === "NotAllowedError" ? "denied" : "failed");
        }
      }
    }

    void start();
    return () => {
      stopped = true;
      stop?.();
    };
  }, [attempt]);

  const failure = camera === "denied" || camera === "failed" ? FAILURES[camera] : undefined;

  return (
    <div
      data-theme="dark"
      className={classNames("overflow-hidden bg-bg-canvas", covered ? "pointer-events-none absolute size-px opacity-0" : "relative", className)}
    >
      <video ref={video} muted playsInline aria-label="카메라" className="absolute inset-0 size-full object-cover" />
      {failure ? (
        <div role="alert" className="absolute inset-0 flex flex-col items-center justify-center gap-sm overflow-y-auto bg-bg-canvas p-xl text-center">
          <CameraOff aria-hidden className="size-icon-xl text-icon-secondary" />
          <p className="text-heading-small text-text-primary">{failure.title}</p>
          <p className="text-body-medium text-text-secondary">{failure.description}</p>
          <Button
            variant="secondary"
            size="medium"
            onClick={() => {
              setCamera("starting");
              setAttempt(attempt + 1);
            }}
          >
            카메라 다시 켜기
          </Button>
        </div>
      ) : (
        <div className="absolute inset-0 flex flex-col items-center justify-center gap-xl p-xl">
          <div aria-hidden className="relative aspect-square h-[248px] max-h-[70%] md:h-[280px]">
            {["top-0 left-0 border-t-4 border-l-4", "top-0 right-0 border-t-4 border-r-4", "bottom-0 left-0 border-b-4 border-l-4", "right-0 bottom-0 border-r-4 border-b-4"].map(
              (corner) => (
                <span key={corner} className={classNames("absolute size-icon-xl border-icon-primary", corner)} />
              ),
            )}
          </div>
          <p className="rounded-sm bg-bg-scrim px-sm py-2xs text-center text-label-medium text-text-primary">
            {camera === "starting" ? "카메라를 켜는 중입니다" : guide}
          </p>
        </div>
      )}
    </div>
  );
}
