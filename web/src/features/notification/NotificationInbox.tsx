"use client";

import { useQuery } from "@tanstack/react-query";
import { Bell } from "lucide-react";
import { QueryView } from "@/shared/layout/QueryView";
import { TabPage } from "@/shared/layout/TabPage";
import { classNames } from "@/shared/lib/classNames";
import { formatFullDate, formatMonthDay, koreanToday } from "@/shared/lib/koreanTime";
import { EmptyState } from "@/shared/ui/EmptyState";
import { openInbox, type InboxItem } from "./notificationApi";

/** 알림함 — 문자와 이메일로 보낸 안내를 다시 본다. 지난번에 연 뒤 새로 온 것만 굵게 보인다 */
export function NotificationInbox() {
  // 여는 순간 읽은 것이 되므로, 보는 동안에는 다시 부르지 않고 다음에 열 때는 새로 부른다
  const query = useQuery({ queryKey: ["notification-inbox"], queryFn: openInbox, staleTime: Infinity, gcTime: 0 });

  return (
    <TabPage title="알림" description="문자·이메일로 보낸 안내를 여기에도 모아 둡니다">
      <div className="flex flex-1 flex-col bg-bg-surface">
        <QueryView query={query}>
          {(items) =>
            items.length > 0 ? (
              <ul>
                {items.map((item) => (
                  <InboxRow key={item.id} item={item} />
                ))}
              </ul>
            ) : (
              <div className="my-auto">
                <EmptyState icon={Bell} title="받은 알림이 없습니다" description="예매와 공연 안내를 보내면 여기에도 1년 동안 남습니다." />
              </div>
            )
          }
        </QueryView>
      </div>
    </TabPage>
  );
}

function InboxRow({ item: { title, body, sentAt, isNew } }: { item: InboxItem }) {
  const sentOn = sentAt.slice(0, 4) === koreanToday().slice(0, 4) ? formatMonthDay(sentAt) : formatFullDate(sentAt);
  return (
    <li className={classNames("relative px-3xl py-sm", isNew && "bg-bg-brand-subtle")}>
      {isNew && <span aria-hidden className="absolute start-md top-[20px] size-xs rounded-full bg-bg-brand" />}
      <h2 className={classNames("break-words text-text-primary", isNew ? "text-heading-small" : "text-body-large")}>
        {isNew && <span className="sr-only">새 알림:</span>} {title} · {sentOn}
      </h2>
      <p className="mt-2xs text-caption break-words whitespace-pre-line text-text-secondary">
        <LinkedText text={body.trim()} />
      </p>
    </li>
  );
}

/** 글 속의 주소를 누를 수 있게 한다 */
function LinkedText({ text }: { text: string }) {
  return text.split(/(https?:\/\/\S+)/).map((part, index) =>
    index % 2 === 1 ? (
      <a key={index} href={part} className="break-all text-text-brand underline">
        {part}
      </a>
    ) : (
      part
    ),
  );
}
