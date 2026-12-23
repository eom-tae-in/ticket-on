import type { ReactNode } from "react";

/** 약관과 처리방침의 본문 틀 */
export function LegalDocument({ introduction, children }: { introduction?: string; children: ReactNode }) {
  return (
    <article className="flex flex-col gap-2xl pt-md pb-sm text-body-medium">
      <div className="flex flex-col gap-xs">
        {introduction && <p>{introduction}</p>}
        {/* 시행일은 문구를 확정한 뒤 실제 오픈 전에 채운다(docs/01) */}
        <p className="text-caption text-text-tertiary">시행일 준비 중</p>
      </div>
      {children}
    </article>
  );
}

export function Section({ title, children }: { title: string; children: ReactNode }) {
  return (
    <section className="flex flex-col gap-sm">
      <h2 className="text-heading-small">{title}</h2>
      {children}
    </section>
  );
}

export function BulletList({ items }: { items: readonly string[] }) {
  return (
    <ul className="list-disc pl-lg">
      {items.map((item) => (
        <li key={item}>{item}</li>
      ))}
    </ul>
  );
}

/** 이름은 왼쪽, 설명은 오른쪽에 나란히 적는 목록 */
export function DescriptionList({ items }: { items: readonly (readonly [name: string, description: string])[] }) {
  return (
    <dl className="grid grid-cols-[auto_1fr] gap-x-md gap-y-xs text-body-small">
      {items.map(([name, description]) => (
        <div key={name} className="contents">
          <dt className="text-text-tertiary">{name}</dt>
          <dd>{description}</dd>
        </div>
      ))}
    </dl>
  );
}
