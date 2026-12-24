"use client";

import { useRef, useState, type KeyboardEvent, type PointerEvent } from "react";
import { Button } from "@/shared/ui/Button";
import { Dialog } from "@/shared/ui/Dialog";
import { cropArea, keepCovered, MAX_ZOOM, scaledSize, WHOLE_VIEW, type CropView } from "./crop";

const JPEG_QUALITY = 0.9;
const KEY_STEP = 0.02;
const ARROWS: Record<string, [number, number]> = {
  ArrowLeft: [-KEY_STEP, 0],
  ArrowRight: [KEY_STEP, 0],
  ArrowUp: [0, -KEY_STEP],
  ArrowDown: [0, KEY_STEP],
};

type ImageCropDialogProps = {
  title: string;
  /** 어디에 어떤 모양으로 보이는지 */
  description: string;
  /** 자르는 창의 이름 — "포스터에 담을 자리" */
  frameLabel: string;
  imageUrl: string;
  /** 잘라 낼 모양의 너비 ÷ 높이 */
  ratio: number;
  /** 잘라 낸 그림의 최대 너비(px). 화면에서 가장 크게 보일 때의 두 배쯤이면 된다 */
  maxWidth: number;
  onCrop: (image: Blob) => void;
  onUnreadable: () => void;
  onClose: () => void;
};

/** 고른 그림을 옮기고 키워 정해진 모양으로 자르는 창 */
export function ImageCropDialog({
  title,
  description,
  frameLabel,
  imageUrl,
  ratio,
  maxWidth,
  onCrop,
  onUnreadable,
  onClose,
}: ImageCropDialogProps) {
  const imageRef = useRef<HTMLImageElement>(null);
  const [image, setImage] = useState<{ width: number; height: number }>();
  const [view, setView] = useState<CropView>(WHOLE_VIEW);
  const [cropping, setCropping] = useState(false);
  const size = image && scaledSize(image, view.zoom, ratio);

  function change(next: CropView) {
    if (image) {
      setView(keepCovered(next, image, ratio));
    }
  }

  function drag(event: PointerEvent<HTMLDivElement>) {
    if (event.buttons === 0) {
      return;
    }
    const { width, height } = event.currentTarget.getBoundingClientRect();
    change({ ...view, offsetX: view.offsetX + event.movementX / width, offsetY: view.offsetY + event.movementY / height });
  }

  function moveByKey(event: KeyboardEvent) {
    const arrow = ARROWS[event.key];
    if (arrow) {
      event.preventDefault();
      change({ ...view, offsetX: view.offsetX + arrow[0], offsetY: view.offsetY + arrow[1] });
    }
  }

  async function crop() {
    if (!imageRef.current || !image) {
      return;
    }
    setCropping(true);
    const cropped = await draw(imageRef.current, cropArea(view, image, ratio), ratio, maxWidth);
    setCropping(false);
    if (cropped) {
      onCrop(cropped);
    } else {
      onUnreadable();
    }
  }

  return (
    <Dialog
      open
      title={title}
      onClose={onClose}
      actions={
        <>
          <Button variant="secondary" size="medium" onClick={onClose}>
            취소
          </Button>
          <Button size="medium" pending={cropping} disabled={!image} onClick={crop}>
            자르기
          </Button>
        </>
      }
    >
      <div className="flex flex-col items-center gap-md">
        <p>{description} 끌어서 옮기고 아래 막대로 키웁니다.</p>
        <div
          role="group"
          aria-label={`${frameLabel}. 화살표 키로 옮깁니다`}
          tabIndex={0}
          onPointerDown={(event) => event.currentTarget.setPointerCapture(event.pointerId)}
          onPointerMove={drag}
          onKeyDown={moveByKey}
          className="relative w-[240px] cursor-grab touch-none overflow-hidden rounded-md bg-bg-muted active:cursor-grabbing"
          style={{ aspectRatio: ratio }}
        >
          {/* 토큰의 none이 0이라 max-w-none은 너비를 없앤다 */}
          {/* eslint-disable-next-line @next/next/no-img-element */}
          <img
            ref={imageRef}
            src={imageUrl}
            alt=""
            draggable={false}
            onLoad={({ currentTarget }) => setImage({ width: currentTarget.naturalWidth, height: currentTarget.naturalHeight })}
            onError={onUnreadable}
            className="absolute max-w-[none] select-none"
            style={
              size
                ? {
                    width: `${size.width * 100}%`,
                    height: `${size.height * 100}%`,
                    left: `${(0.5 + view.offsetX - size.width / 2) * 100}%`,
                    top: `${(0.5 + view.offsetY - size.height / 2) * 100}%`,
                  }
                : { opacity: 0 }
            }
          />
        </div>
        <label className="flex min-h-control-md w-[240px] items-center gap-sm text-label-medium text-text-primary">
          크기
          <input
            type="range"
            min={1}
            max={MAX_ZOOM}
            step={0.01}
            value={view.zoom}
            onChange={(event) => change({ ...view, zoom: Number(event.target.value) })}
            className="min-w-0 flex-1 accent-bg-brand"
          />
        </label>
      </div>
    </Dialog>
  );
}

function draw(image: HTMLImageElement, area: ReturnType<typeof cropArea>, ratio: number, maxWidth: number): Promise<Blob | null> {
  const canvas = document.createElement("canvas");
  // 원래 그림보다 크게 늘리지 않는다. 3:4도 세로가 정수가 되게 가로를 3의 배수로 맞춘다
  canvas.width = Math.max(3, Math.floor(Math.min(area.width, maxWidth) / 3) * 3);
  canvas.height = canvas.width / ratio;
  const context = canvas.getContext("2d");
  if (!context) {
    return Promise.resolve(null);
  }
  // JPEG에는 투명이 없어 비치는 곳이 검게 된다
  context.fillStyle = "white";
  context.fillRect(0, 0, canvas.width, canvas.height);
  context.drawImage(image, area.x, area.y, area.width, area.height, 0, 0, canvas.width, canvas.height);
  return new Promise((resolve) => canvas.toBlob(resolve, "image/jpeg", JPEG_QUALITY));
}
