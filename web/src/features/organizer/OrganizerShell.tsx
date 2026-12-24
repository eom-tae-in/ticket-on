"use client";

import { useQuery } from "@tanstack/react-query";
import { Building2, CalendarDays, ChevronDown, CircleUser, Landmark, LogOut, Megaphone, Users } from "lucide-react";
import type { ReactNode } from "react";
import { ConsolePage } from "@/shared/layout/ConsolePage";
import { QueryView } from "@/shared/layout/QueryView";
import {
  eventsPage,
  MY_PROFILE_PAGE,
  myProfilePage,
  organizerSettingsPage,
  publicProfilePage,
  staffPage,
} from "@/shared/navigation/organizerPages";
import { ButtonLink } from "@/shared/ui/Button";
import { EmptyState } from "@/shared/ui/EmptyState";
import { Menu, type MenuItem } from "@/shared/ui/Menu";
import { Sidebar, SidebarButton, SidebarItem } from "@/shared/ui/Sidebar";
import { getMyProfile, getOrganizerHome, MY_PROFILE_KEY, ORGANIZER_HOME_KEY, type Affiliation, type OrganizerHome } from "./organizerApi";
import { NEW_APPLICATION_PAGE, ORGANIZER_HOME_PAGE, reopeningPage } from "./organizerPages";
import { STAFF_ROLE_NAMES } from "@/shared/organizer/staffRole";
import { useLogOut } from "./useLogOut";

/** 주최자 하나를 고른 뒤의 화면 틀 — 왼쪽에 주최자 전환과 메뉴가 있다 */
export function OrganizerShell({ organizerId, children }: { organizerId: string; children: ReactNode }) {
  const home = useQuery({ queryKey: ORGANIZER_HOME_KEY, queryFn: getOrganizerHome });

  return (
    <QueryView query={home}>
      {(data) => {
        const affiliation = data.affiliations.find((candidate) => String(candidate.organizerId) === organizerId);
        return affiliation ? (
          <ConsolePage sidebar={<OrganizerSidebar home={data} affiliation={affiliation} />}>{children}</ConsolePage>
        ) : (
          <NotAffiliated />
        );
      }}
    </QueryView>
  );
}

function OrganizerSidebar({ home, affiliation }: { home: OrganizerHome; affiliation: Affiliation }) {
  const logOut = useLogOut();

  return (
    <Sidebar
      label="주최 메뉴"
      identity={<OrganizerSwitcher home={home} current={affiliation} />}
      footer={
        <SidebarButton icon={LogOut} onClick={() => logOut.run()}>
          로그아웃
        </SidebarButton>
      }
    >
      <SidebarItem href={eventsPage(affiliation.organizerId)} icon={CalendarDays}>
        내 행사
      </SidebarItem>
      <SidebarItem href={staffPage(affiliation.organizerId)} icon={Users}>
        운영진
      </SidebarItem>
      <SidebarItem href={publicProfilePage(affiliation.organizerId)} icon={Megaphone}>
        주최자 공개 정보
      </SidebarItem>
      {affiliation.role === "OWNER" && (
        <SidebarItem href={organizerSettingsPage(affiliation.organizerId)} icon={Landmark}>
          주최자 정보 · 정산 계좌
        </SidebarItem>
      )}
      <SidebarItem
        href={myProfilePage(affiliation.organizerId)}
        icon={CircleUser}
        isSelected={(pathname) => pathname === MY_PROFILE_PAGE}
      >
        내 프로필
      </SidebarItem>
    </Sidebar>
  );
}

function OrganizerSwitcher({ home, current }: { home: OrganizerHome; current: Affiliation }) {
  const profile = useQuery({ queryKey: MY_PROFILE_KEY, queryFn: getMyProfile });
  const identity = [STAFF_ROLE_NAMES[current.role], profile.data?.nickname].filter(Boolean).join(" · ");

  return (
    <Menu
      label="주최자 전환"
      items={switcherItems(home, current)}
      trigger={(button) => (
        <button
          {...button}
          type="button"
          className="flex w-full items-center gap-xs rounded-md bg-bg-subtle p-sm text-start hover:bg-bg-muted"
        >
          <span className="flex min-w-0 flex-1 flex-col">
            <span className="truncate text-label-medium text-text-primary">{current.organizerName}</span>
            <span className="truncate text-caption text-text-secondary">{identity}</span>
          </span>
          <ChevronDown aria-hidden className="size-icon-md shrink-0 text-icon-secondary" />
        </button>
      )}
    />
  );
}

function switcherItems(home: OrganizerHome, current: Affiliation): MenuItem[] {
  const organizers = home.affiliations.map(({ organizerId, organizerName, role }) => ({
    label: organizerName,
    description: STAFF_ROLE_NAMES[role],
    current: organizerId === current.organizerId,
    href: eventsPage(organizerId),
  }));
  const waiting = [
    home.receivedInvitations.length > 0 && `받은 초대 ${home.receivedInvitations.length}`,
    home.applicationUnderReview && "심사 중인 신청",
    home.rejectedApplication && "반려된 신청",
  ].filter((text) => typeof text === "string");

  return [
    ...organizers,
    ...(waiting.length > 0 ? [{ label: waiting.join(" · "), href: ORGANIZER_HOME_PAGE }] : []),
    // 심사 중인 신청이 있으면 새로 신청할 수 없다
    ...(home.applicationUnderReview
      ? []
      : [
          ...home.reopenableOrganizers.map((closed) => ({
            label: `${closed.organizerName} 다시 열기`,
            description: "닫은 주최자",
            href: reopeningPage(closed.organizerId),
          })),
          { label: "새 주최자 신청", href: NEW_APPLICATION_PAGE },
        ]),
  ];
}

/** 소속되지 않은 주최자의 주소로 들어왔다 — 초대가 취소됐거나 운영진에서 빠졌다 */
function NotAffiliated() {
  return (
    <main className="flex min-h-dvh items-center justify-center bg-bg-canvas">
      <EmptyState
        icon={Building2}
        title="이 주최자의 운영진이 아닙니다"
        description="소유자에게 초대를 요청하거나, 다른 주최자를 골라 주세요."
        action={
          <ButtonLink href={ORGANIZER_HOME_PAGE} variant="secondary" size="medium">
            내 주최자로 가기
          </ButtonLink>
        }
      />
    </main>
  );
}
