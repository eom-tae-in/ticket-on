import type { ReactNode } from "react";
import { classNames } from "@/shared/lib/classNames";
import { BackButton } from "./BackButton";

type TopAppBarProps = {
  /** 화면 제목. 한 줄이고 넘치면 말줄임한다. 제목이 본문에 있는 화면은 비운다 */
  title?: string;
  /** 링크로 바로 들어와 돌아갈 화면이 없을 때 뒤로 가기가 여는 주소. 없으면 뒤로 가기를 두지 않는다 */
  backHref?: string;
  /** 오른쪽 IconButton. 둘까지 */
  actions?: ReactNode;
  /** transparent는 포스터 위에 얹는다. 그림이 밝아도 버튼이 보이게 위쪽을 어둡게 한다 */
  variant?: "surface" | "transparent";
  /** 본문에 있는 제목을 스크롤한 뒤 다시 보이는 것이면 true. 읽어 주는 도구가 제목을 두 번 읽지 않는다 */
  titleRepeated?: boolean;
};

/** Figma Top App Bar */
export function TopAppBar({ title, backHref, actions, variant = "surface", titleRepeated = false }: TopAppBarProps) {
  const transparent = variant === "transparent";
  const Title = titleRepeated ? "p" : "h1";
  return (
    <header
      data-theme={transparent ? "dark" : undefined}
      className={classNames(
        "flex h-[56px] w-full shrink-0 items-center gap-2xs px-2xs",
        transparent ? "bg-linear-to-b from-bg-scrim to-transparent" : "border-b border-border-subtle bg-bg-surface",
      )}
    >
      {backHref && <BackButton fallbackHref={backHref} />}
      {title && (
        <Title
          aria-hidden={titleRepeated || undefined}
          className={classNames("min-w-0 flex-1 truncate text-heading-small text-text-primary", !backHref && "ps-md")}
        >
          {title}
        </Title>
      )}
      {actions && <div className="ms-auto flex gap-2xs">{actions}</div>}
    </header>
  );
}
