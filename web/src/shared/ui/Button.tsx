import { LoaderCircle } from "lucide-react";
import Link from "next/link";
import type { ComponentProps, ReactNode } from "react";
import { buttonClassName, type ButtonStyle } from "./buttonStyles";

type Icons = {
  /** 글자 앞 그림. 크기는 size-icon-md, 색은 글자를 따른다 */
  leadingIcon?: ReactNode;
  trailingIcon?: ReactNode;
};

type ButtonProps = ButtonStyle &
  Icons &
  Omit<ComponentProps<"button">, "className"> & {
    /** 처리 중 — 누를 수 없고 돌아가는 그림을 보인다. 초점은 그대로 둔다 */
    pending?: boolean;
  };

/** Figma Button · Button Danger */
export function Button({
  variant,
  size,
  fullWidth,
  leadingIcon,
  trailingIcon,
  pending = false,
  disabled = false,
  type = "button",
  onClick,
  children,
  ...rest
}: ButtonProps) {
  return (
    <button
      {...rest}
      type={type}
      disabled={disabled}
      aria-disabled={pending || undefined}
      aria-busy={pending || undefined}
      onClick={pending ? (event) => event.preventDefault() : onClick}
      className={buttonClassName({ variant, size, fullWidth }, disabled || pending)}
    >
      {pending ? <LoaderCircle aria-hidden className="size-icon-md shrink-0 animate-spin motion-reduce:animate-none" /> : leadingIcon}
      {children}
      {trailingIcon}
    </button>
  );
}

type ButtonLinkProps = ButtonStyle & Icons & Omit<ComponentProps<typeof Link>, "className">;

/** 버튼 모양의 링크 — 다른 화면으로 옮기는 것은 버튼 대신 이것을 쓴다 */
export function ButtonLink({ variant, size, fullWidth, leadingIcon, trailingIcon, children, ...rest }: ButtonLinkProps) {
  return (
    <Link {...rest} className={buttonClassName({ variant, size, fullWidth })}>
      {leadingIcon}
      {children}
      {trailingIcon}
    </Link>
  );
}
