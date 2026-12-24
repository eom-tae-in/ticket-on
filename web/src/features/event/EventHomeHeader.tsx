import { Search, Ticket, UserRound } from "lucide-react";
import Form from "next/form";
import Link from "next/link";
import { MY_TICKETS_HREF } from "@/shared/navigation/bookingPages";
import { MY_HREF } from "@/shared/navigation/myPages";
import { TopAppBar } from "@/shared/ui/TopAppBar";
import type { EventListFilter } from "./eventListFilter";

/** 홈의 머리 — 이름과 검색 버튼. 검색을 열면 검색창이 된다 */
export function EventHomeHeader({ keyword, sort }: Pick<EventListFilter, "keyword" | "sort">) {
  if (keyword === undefined) {
    return (
      <header className="flex h-[56px] items-center justify-between ps-lg pe-2xs">
        <h1 className="text-heading-large text-text-primary">
          ticket-<span className="text-text-brand">on</span>
        </h1>
        <div className="flex">
          <Link
            href="/?keyword="
            aria-label="검색"
            className="flex size-control-md items-center justify-center rounded-md text-icon-primary hover:bg-bg-neutral"
          >
            <Search aria-hidden className="size-icon-lg" />
          </Link>
          {/* 좁은 화면에서는 아래 탭으로 연다 */}
          <Link
            href={MY_TICKETS_HREF}
            aria-label="내 티켓"
            className="hidden size-control-md items-center justify-center rounded-md text-icon-primary hover:bg-bg-neutral md:flex"
          >
            <Ticket aria-hidden className="size-icon-lg" />
          </Link>
          <Link
            href={MY_HREF}
            aria-label="마이"
            className="hidden size-control-md items-center justify-center rounded-md text-icon-primary hover:bg-bg-neutral md:flex"
          >
            <UserRound aria-hidden className="size-icon-lg" />
          </Link>
        </div>
      </header>
    );
  }
  return (
    <>
      <TopAppBar title="검색" backHref="/" />
      <Form action="/" role="search" className="relative px-lg pt-sm pb-xs">
        <Search aria-hidden className="pointer-events-none absolute start-2xl top-[28px] size-icon-md text-icon-secondary" />
        <input
          // 검색어가 바뀌어 다시 그려지면 칸의 글자도 따라간다
          key={keyword}
          type="search"
          name="keyword"
          defaultValue={keyword}
          autoFocus={keyword === ""}
          maxLength={100}
          enterKeyHint="search"
          aria-label="행사 이름이나 주최자 이름"
          placeholder="행사 이름이나 주최자 이름"
          className="h-control-lg w-full rounded-md border border-border-strong bg-bg-surface ps-3xl pe-md text-body-large text-text-primary placeholder:text-text-tertiary"
        />
        {sort !== "SESSION_DATE" && <input type="hidden" name="sort" value={sort} />}
      </Form>
    </>
  );
}
