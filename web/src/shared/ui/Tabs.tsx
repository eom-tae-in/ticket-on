import Link from "next/link";
import { classNames } from "@/shared/lib/classNames";

type TabsProps = {
  /** 무엇의 탭인지 */
  label: string;
  tabs: readonly { label: string; href: string; selected?: boolean }[];
};

/** Figma Tab — 화면을 옮기는 탭. 고른 것은 굵은 글자와 밑줄로 알린다. 좁으면 옆으로 민다 */
export function Tabs({ label, tabs }: TabsProps) {
  return (
    <nav aria-label={label} className="flex overflow-x-auto border-b border-border-default">
      {tabs.map(({ label: tabLabel, href, selected = false }) => (
        <Link
          key={href}
          href={href}
          aria-current={selected ? "page" : undefined}
          className={classNames(
            "flex h-control-md shrink-0 items-center border-b-2 px-md whitespace-nowrap",
            selected ? "border-border-brand text-label-medium text-text-primary" : "border-transparent text-body-medium text-text-secondary hover:text-text-primary",
          )}
        >
          {tabLabel}
        </Link>
      ))}
    </nav>
  );
}
