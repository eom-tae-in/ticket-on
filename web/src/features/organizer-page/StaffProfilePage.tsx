import { Building2 } from "lucide-react";
import type { Metadata } from "next";
import { PageSection } from "@/shared/layout/PageSection";
import { PageUnavailable } from "@/shared/layout/PageUnavailable";
import { organizerPageHref } from "@/shared/organizer/publicPages";
import { STAFF_ROLE_NAMES } from "@/shared/organizer/staffRole";
import { Badge } from "@/shared/ui/Badge";
import { InitialAvatar } from "@/shared/ui/InitialAvatar";
import { LinkRow } from "@/shared/ui/LinkRow";
import { TopAppBar } from "@/shared/ui/TopAppBar";
import { loadStaffProfile, type StaffProfile } from "./loadPages";

type Participation = StaffProfile["participatedOrganizers"][number];

const NOT_FOUND = "운영진을 찾을 수 없습니다";

/** 링크 미리보기 — 닉네임과 한 줄 소개. 사람의 페이지라 검색에는 올리지 않는다 */
export async function staffProfileMetadata(staffAccountId: string): Promise<Metadata> {
  const profile = await loadStaffProfile(staffAccountId);
  return { title: profile?.nickname ?? NOT_FOUND, description: profile?.introduction ?? undefined, robots: { index: false } };
}

/** 운영진 프로필 — 누구나 로그인 없이 본다 */
export async function StaffProfilePage({ staffAccountId }: { staffAccountId: string }) {
  const profile = await loadStaffProfile(staffAccountId);
  return profile ? <StaffProfileView profile={profile} /> : <PageUnavailable title="운영진 프로필" message={NOT_FOUND} />;
}

export function StaffProfileView({ profile }: { profile: StaffProfile }) {
  return (
    <main className="mx-auto min-h-dvh w-full max-w-[480px] bg-bg-surface">
      <TopAppBar title="운영진 프로필" titleRepeated backHref="/" />
      <div className="flex items-center gap-md px-lg py-lg">
        <InitialAvatar avatar={profile.avatar} shape="person" />
        <div className="flex min-w-0 flex-col gap-2xs">
          <h1 className="text-heading-xl break-words text-text-primary">{profile.nickname}</h1>
          {profile.introduction && <p className="text-body-medium break-words text-text-secondary">{profile.introduction}</p>}
        </div>
      </div>
      <PageSection title="참여한 주최자">
        {profile.participatedOrganizers.length > 0 ? (
          <ul>
            {profile.participatedOrganizers.toSorted(recentFirst).map((each) => (
              <li key={`${each.organizerId} ${each.startedAt}`}>
                <LinkRow
                  href={organizerPageHref(each.organizerId)}
                  icon={Building2}
                  title={each.organizerName}
                  caption={`${STAFF_ROLE_NAMES[each.role]} · ${yearsOf(each)}`}
                  badge={each.activityEnded && <Badge>활동 종료</Badge>}
                />
              </li>
            ))}
          </ul>
        ) : (
          <p className="text-body-medium text-text-secondary">아직 참여한 주최자가 없습니다.</p>
        )}
        <p className="text-caption text-text-tertiary">실명 · 이메일 · 관객으로서 예매한 내역은 보이지 않습니다.</p>
      </PageSection>
    </main>
  );
}

/** 지금 참여하는 곳이 먼저, 그 안에서는 나중에 시작한 곳이 먼저 */
function recentFirst(one: Participation, other: Participation): number {
  return Number(Boolean(one.endedAt)) - Number(Boolean(other.endedAt)) || other.startedAt.localeCompare(one.startedAt);
}

/** 2019~, 2023~2024, 한 해 안이면 2023 */
function yearsOf({ startedAt, endedAt }: Participation): string {
  const [start, end] = [startedAt.slice(0, 4), endedAt?.slice(0, 4)];
  if (!end) {
    return `${start}~`;
  }
  return start === end ? start : `${start}~${end}`;
}
