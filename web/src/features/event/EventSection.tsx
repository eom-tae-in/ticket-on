import type { ReactNode } from "react";

type EventSectionProps = {
  title: string;
  caption?: string;
  children: ReactNode;
};

/** 행사 상세의 한 구역 — 위에 굵은 선, 제목과 짧은 설명 */
export function EventSection({ title, caption, children }: EventSectionProps) {
  return (
    <section className="flex flex-col gap-sm border-t-8 border-border-subtle px-lg py-xl">
      <div className="flex flex-wrap items-baseline gap-x-xs">
        <h2 className="text-heading-small text-text-primary">{title}</h2>
        {caption && <p className="text-caption text-text-tertiary">{caption}</p>}
      </div>
      {children}
    </section>
  );
}
