import Link from "next/link";

/**
 * 운영자 정보 — 전자상거래법에 따라 모든 페이지 하단에 둔다(docs/01 "우리 운영자 정보").
 * 테스트 운영 중에는 자리만 두고, 값은 실제 오픈 전에 채운다.
 */
const OPERATOR_INFORMATION: readonly { label: string; value?: string }[] = [
  { label: "상호" },
  { label: "대표자" },
  { label: "주소" },
  { label: "전화번호" },
  { label: "이메일" },
  { label: "사업자등록번호" },
  { label: "통신판매업 신고번호" },
  { label: "호스팅 제공자" },
];

/** 모든 페이지 하단 — 약관 링크, 운영자 정보, 통신판매중개자 고지 */
export function SiteFooter() {
  return (
    <footer className="bg-bg-subtle px-lg pt-xl pb-lg text-caption text-text-tertiary">
      <div className="mx-auto flex max-w-[1100px] flex-col gap-xs">
        <p className="text-label-small text-text-secondary">ticket-on</p>
        <dl className="flex flex-wrap gap-x-md gap-y-2xs">
          {OPERATOR_INFORMATION.map(({ label, value = "준비 중" }) => (
            <div key={label} className="flex gap-2xs">
              <dt>{label}</dt>
              <dd>{value}</dd>
            </div>
          ))}
        </dl>
        <p>
          ticket-on은 통신판매중개자로서 통신판매의 당사자가 아닙니다. 행사의 내용과 진행에 대한 책임은 주최자에게 있습니다.
        </p>
        <nav aria-label="약관" className="-my-xs flex gap-lg text-label-small text-text-secondary">
          <Link href="/terms" className="flex min-h-control-md items-center">
            이용약관
          </Link>
          <Link href="/privacy" className="flex min-h-control-md items-center">
            개인정보처리방침
          </Link>
        </nav>
      </div>
    </footer>
  );
}
