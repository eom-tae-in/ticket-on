"use client";

import { ImagePlus } from "lucide-react";
import { useEffect, useRef, useState } from "react";
import { ImageCropDialog } from "@/shared/image/ImageCropDialog";
import { useToast } from "@/shared/ui/Toast";

type PosterFieldProps = {
  /** 이미 올린 포스터 */
  posterUrl?: string | null;
  error?: string;
  /** 더는 바꿀 수 없으면 그림만 보인다 */
  locked?: boolean;
  onPick: (poster: Blob) => void;
};

/** 포스터 고르기 — 그림을 고르면 3:4로 자르는 창을 연다 */
export function PosterField({ posterUrl, error, locked = false, onPick }: PosterFieldProps) {
  const inputRef = useRef<HTMLInputElement>(null);
  const showToast = useToast();
  const [original, setOriginal] = useState<string>();
  const [picked, setPicked] = useState<string>();
  const shown = picked ?? posterUrl;

  // 화면에 보이려고 만든 주소는 다 쓰면 놓아준다
  useEffect(() => () => release(original), [original]);
  useEffect(() => () => release(picked), [picked]);

  return (
    <div className="flex w-[180px] flex-col gap-2xs">
      <p id="poster-label" className="text-label-medium text-text-primary">
        포스터
      </p>
      <button
        type="button"
        disabled={locked}
        aria-labelledby="poster-label"
        aria-describedby="poster-help"
        onClick={() => inputRef.current?.click()}
        className="group relative flex h-[240px] w-[180px] flex-col items-center justify-center gap-xs overflow-hidden rounded-md border border-dashed border-border-strong bg-bg-canvas hover:bg-bg-subtle disabled:cursor-not-allowed"
      >
        {shown ? (
          <>
            {/* 서버가 준 주소나 방금 고른 파일이라 next/image로 줄일 수 없다 */}
            {/* eslint-disable-next-line @next/next/no-img-element */}
            <img src={shown} alt="올린 포스터" className="size-full object-cover" />
            {!locked && <span className="absolute inset-x-0 bottom-0 bg-bg-scrim py-xs text-label-medium text-text-on-brand">바꾸기</span>}
          </>
        ) : (
          <>
            <ImagePlus aria-hidden className="size-icon-lg text-icon-secondary" />
            <span className="text-label-medium text-text-primary">포스터 올리기</span>
          </>
        )}
      </button>
      <p id="poster-help" className={error ? "text-caption text-text-danger" : "text-caption text-text-secondary"}>
        {error ?? (locked ? undefined : "3:4 세로 고정 · 고른 뒤 잘라 맞춥니다")}
      </p>
      <input
        ref={inputRef}
        type="file"
        accept="image/png,image/jpeg"
        hidden
        aria-label="포스터 파일"
        onChange={(event) => {
          const file = event.target.files?.[0];
          // 같은 파일을 다시 골라도 알아차리게 비운다
          event.target.value = "";
          if (file) {
            setOriginal(URL.createObjectURL(file));
          }
        }}
      />
      {original && (
        <ImageCropDialog
          title="포스터 자르기"
          description="목록과 행사 화면에 이 모양으로 보입니다."
          frameLabel="포스터에 담을 자리"
          ratio={3 / 4}
          maxWidth={1200}
          imageUrl={original}
          onClose={() => setOriginal(undefined)}
          onUnreadable={() => {
            setOriginal(undefined);
            showToast("그림을 열 수 없습니다. PNG나 JPEG 파일을 골라 주세요", "error");
          }}
          onCrop={(poster) => {
            setOriginal(undefined);
            setPicked(URL.createObjectURL(poster));
            onPick(poster);
          }}
        />
      )}
    </div>
  );
}

function release(url: string | undefined) {
  if (url) {
    URL.revokeObjectURL(url);
  }
}
