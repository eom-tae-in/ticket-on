"use client";

import { useQuery } from "@tanstack/react-query";
import { List, LogOut } from "lucide-react";
import type { ReactNode } from "react";
import { ConsolePage } from "@/shared/layout/ConsolePage";
import { useAction } from "@/shared/lib/useAction";
import { leaveTo } from "@/shared/navigation/leaveTo";
import { Sidebar, SidebarButton, SidebarItem } from "@/shared/ui/Sidebar";
import { getWorkQueue, logOutAdmin, WORK_QUEUE_KEY } from "./adminReviewApi";
import { TASK_PAGE_PREFIX, WORK_QUEUE_PAGE } from "./workKinds";

/** 관리자 화면 틀 */
export function AdminShell({ children }: { children: ReactNode }) {
  const queue = useQuery({ queryKey: WORK_QUEUE_KEY, queryFn: getWorkQueue });
  const logOut = useAction(async () => {
    await logOutAdmin();
    await leaveTo("/admin/login");
  });

  return (
    <ConsolePage
      sidebar={
        <Sidebar
          label="관리자 메뉴"
          identity={
            <div className="flex flex-col rounded-md bg-bg-subtle p-sm">
              <span className="text-label-medium text-text-primary">ticket-on 관리자</span>
              <span className="text-caption text-text-secondary">플랫폼 관리자</span>
            </div>
          }
          footer={
            <SidebarButton icon={LogOut} onClick={() => logOut.run()}>
              로그아웃
            </SidebarButton>
          }
        >
          <SidebarItem href={WORK_QUEUE_PAGE} icon={List} count={queue.data?.length} isSelected={isWorkQueuePage}>
            처리 목록
          </SidebarItem>
        </Sidebar>
      }
    >
      {children}
    </ConsolePage>
  );
}

function isWorkQueuePage(pathname: string): boolean {
  return pathname === WORK_QUEUE_PAGE || pathname.startsWith(TASK_PAGE_PREFIX);
}
