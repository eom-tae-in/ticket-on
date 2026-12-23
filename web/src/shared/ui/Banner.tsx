import { CircleAlert, CircleCheck, Info, TriangleAlert, X, type LucideIcon } from "lucide-react";
import type { ReactNode } from "react";
import { classNames } from "@/shared/lib/classNames";

/** info 정보, success 완료, warning 주의, danger 문제, neutral 참고 */
export type BannerTone = "info" | "success" | "warning" | "danger" | "neutral";

const TONES: Record<BannerTone, { icon: LucideIcon; background: string; iconColor: string }> = {
  info: { icon: Info, background: "bg-bg-info-subtle", iconColor: "text-icon-info" },
  success: { icon: CircleCheck, background: "bg-bg-success-subtle", iconColor: "text-icon-success" },
  warning: { icon: TriangleAlert, background: "bg-bg-warning-subtle", iconColor: "text-icon-warning" },
  danger: { icon: CircleAlert, background: "bg-bg-danger-subtle", iconColor: "text-icon-danger" },
  neutral: { icon: Info, background: "bg-bg-subtle", iconColor: "text-icon-secondary" },
};

type BannerProps = {
  tone?: BannerTone;
  title: string;
  children?: ReactNode;
  /** 이어서 할 행동 — Button(tertiary, medium)이나 ButtonLink */
  action?: ReactNode;
  onClose?: () => void;
};

/** Figma Banner — 화면 안 안내. danger는 나타나는 순간 읽어 준다 */
export function Banner({ tone = "info", title, children, action, onClose }: BannerProps) {
  const { icon: Icon, background, iconColor } = TONES[tone];

  return (
    <div role={tone === "danger" ? "alert" : undefined} className={classNames("flex w-full items-start gap-sm rounded-md p-md", background)}>
      <Icon aria-hidden className={classNames("size-icon-md shrink-0", iconColor)} />
      <div className="flex min-w-0 flex-1 flex-col gap-2xs">
        <p className="text-label-medium text-text-primary">{title}</p>
        {children && <div className="text-body-small text-text-secondary">{children}</div>}
        {action && <div className="-mx-md -mb-xs">{action}</div>}
      </div>
      {onClose && (
        // 그림은 20px이지만 누르는 영역은 44px
        <button
          type="button"
          aria-label="닫기"
          onClick={onClose}
          className="-m-sm flex size-control-md shrink-0 items-center justify-center rounded-md text-icon-secondary"
        >
          <X aria-hidden className="size-icon-md" />
        </button>
      )}
    </div>
  );
}
