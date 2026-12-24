import { withScheme } from "@/shared/lib/links";

/** 주최자가 적은 홈페이지 · SNS */
export function ExternalLinks({ links }: { links: readonly string[] }) {
  if (links.length === 0) {
    return "없음";
  }
  return links.map((link) => (
    <a
      key={link}
      href={withScheme(link)}
      target="_blank"
      rel="noopener noreferrer"
      className="block text-end break-all text-text-brand hover:underline"
    >
      {link}
    </a>
  ));
}
