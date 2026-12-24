import type { components } from "@/shared/api/schema";
import { classNames } from "@/shared/lib/classNames";

/** 서버가 정해 주는 팔레트 번호 순서 */
const BACKGROUNDS = [
  "bg-avatar-1-bg",
  "bg-avatar-2-bg",
  "bg-avatar-3-bg",
  "bg-avatar-4-bg",
  "bg-avatar-5-bg",
  "bg-avatar-6-bg",
  "bg-avatar-7-bg",
  "bg-avatar-8-bg",
];

type InitialAvatarProps = {
  avatar: components["schemas"]["InitialAvatarResponse"];
  /** 주최자는 둥근 네모, 사람은 원 */
  shape: "organizer" | "person";
};

/** Figma Avatar(large) — 그림이 없을 때 이름의 첫 글자와 정해진 색. 이름이 옆에 있어 읽어 주지 않는다 */
export function InitialAvatar({ avatar, shape }: InitialAvatarProps) {
  return (
    <span
      aria-hidden
      className={classNames(
        "flex size-5xl shrink-0 items-center justify-center text-heading-large text-avatar-text",
        shape === "person" ? "rounded-full" : "rounded-lg",
        BACKGROUNDS[avatar.paletteIndex],
      )}
    >
      {avatar.initial}
    </span>
  );
}
