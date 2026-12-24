import Link from "next/link";

type BreadcrumbProps = {
  /** 한 단계 위 화면 */
  parent: { name: string; href: string };
  /** 지금 화면. 제목과 같으면 비운다 */
  current?: string;
};

/** Page Header 위의 자리 표시 — 처리 목록 / 주최자 신청 */
export function Breadcrumb({ parent, current }: BreadcrumbProps) {
  return (
    <nav aria-label="위치">
      <Link href={parent.href} className="hover:underline">
        {parent.name}
      </Link>
      {current && ` / ${current}`}
    </nav>
  );
}
