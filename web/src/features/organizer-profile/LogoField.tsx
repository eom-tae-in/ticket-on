"use client";

import { useQueryClient } from "@tanstack/react-query";
import { useEffect, useRef, useState } from "react";
import { ImageCropDialog } from "@/shared/image/ImageCropDialog";
import { useAction } from "@/shared/lib/useAction";
import { Button } from "@/shared/ui/Button";
import { InitialAvatar } from "@/shared/ui/InitialAvatar";
import { useToast } from "@/shared/ui/Toast";
import { publicProfileKey, removeLogo, uploadLogo, type OrganizerPublicProfile } from "./profileApi";

/** 로고 올리기 — 정사각형으로 자르면 바로 올라간다. 다른 칸의 [저장]을 기다리지 않는다 */
export function LogoField({ profile }: { profile: OrganizerPublicProfile }) {
  const { organizerId, logoUrl, avatar } = profile;
  const inputRef = useRef<HTMLInputElement>(null);
  const queryClient = useQueryClient();
  const showToast = useToast();
  const [original, setOriginal] = useState<string>();
  const change = useAction(async (request: () => Promise<OrganizerPublicProfile>, message: string) => {
    queryClient.setQueryData(publicProfileKey(organizerId), await request());
    showToast(message, "success");
  });

  // 화면에 보이려고 만든 주소는 다 쓰면 놓아준다
  useEffect(
    () => () => {
      if (original) {
        URL.revokeObjectURL(original);
      }
    },
    [original],
  );

  return (
    <div className="flex flex-col gap-2xs">
      <p id="logo-label" className="text-label-medium text-text-primary">
        로고 (선택)
      </p>
      <div className="flex flex-wrap items-center gap-md">
        {logoUrl ? (
          // 서버가 준 주소라 next/image로 줄일 수 없다
          // eslint-disable-next-line @next/next/no-img-element
          <img src={logoUrl} alt="지금 로고" className="size-[80px] rounded-lg border border-border-subtle object-cover" />
        ) : (
          <InitialAvatar avatar={avatar} shape="organizer" />
        )}
        <div className="flex gap-xs">
          <Button
            variant="secondary"
            size="medium"
            pending={change.pending}
            aria-describedby="logo-help"
            onClick={() => inputRef.current?.click()}
          >
            {logoUrl ? "로고 바꾸기" : "이미지 올리기"}
          </Button>
          {logoUrl && (
            <Button variant="tertiary" size="medium" onClick={() => change.run(() => removeLogo(organizerId), "로고를 지웠습니다")}>
              지우기
            </Button>
          )}
        </div>
      </div>
      <p id="logo-help" className="text-caption text-text-secondary">
        정사각형으로 잘라 올립니다. 올리지 않으면 이름 첫 글자와 정해진 색으로 보입니다.
      </p>
      <input
        ref={inputRef}
        type="file"
        accept="image/png,image/jpeg"
        hidden
        aria-label="로고 파일"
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
          title="로고 자르기"
          description="주최자 페이지에 이 모양으로 보입니다."
          frameLabel="로고에 담을 자리"
          ratio={1}
          maxWidth={480}
          imageUrl={original}
          onClose={() => setOriginal(undefined)}
          onUnreadable={() => {
            setOriginal(undefined);
            showToast("그림을 열 수 없습니다. PNG나 JPEG 파일을 골라 주세요", "error");
          }}
          onCrop={(logo) => {
            setOriginal(undefined);
            change.run(() => uploadLogo(organizerId, logo), "로고를 올렸습니다");
          }}
        />
      )}
    </div>
  );
}
