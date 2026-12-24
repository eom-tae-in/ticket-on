"use client";

import { useQuery } from "@tanstack/react-query";
import { Hourglass } from "lucide-react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useEffect } from "react";
import { formatFullDate, formatMonthDayWeekday } from "@/shared/lib/koreanTime";
import { Card } from "@/shared/layout/Card";
import { Loading, QueryView } from "@/shared/layout/QueryView";
import { eventsPage } from "@/shared/navigation/organizerPages";
import { Banner } from "@/shared/ui/Banner";
import { ButtonLink } from "@/shared/ui/Button";
import { EmptyState } from "@/shared/ui/EmptyState";
import { EntryPage, EntryTitle } from "./EntryPage";
import { getOrganizerHome, ORGANIZER_HOME_KEY, type Affiliation, type OrganizerHome as Home } from "./organizerApi";
import { NEW_APPLICATION_PAGE, reopeningPage } from "./organizerPages";
import { ReceivedInvitations } from "./ReceivedInvitations";
import { STAFF_ROLE_NAMES } from "@/shared/organizer/staffRole";

/** 주최 관리에 들어온 첫 화면 — 소속과 신청 상태에 따라 갈래를 나눈다(docs/13 "3. 주최 관리") */
export function OrganizerHome() {
  const home = useQuery({ queryKey: ORGANIZER_HOME_KEY, queryFn: getOrganizerHome });

  return <QueryView query={home}>{(data) => <HomeView home={data} />}</QueryView>;
}

function HomeView({ home }: { home: Home }) {
  const { affiliations, applicationUnderReview, rejectedApplication, receivedInvitations, reopenableOrganizers } = home;

  if (affiliations.length > 0 && !applicationUnderReview && !rejectedApplication && receivedInvitations.length === 0) {
    return <MoveToEvents organizerId={affiliations[0].organizerId} />;
  }
  if (affiliations.length > 0) {
    return (
      <EntryPage>
        <EntryTitle title="내 주최자">들어갈 주최자를 고르세요.</EntryTitle>
        <Affiliations affiliations={affiliations} />
        {applicationUnderReview && <UnderReview application={applicationUnderReview} />}
        {rejectedApplication && <Rejected application={rejectedApplication} />}
        <ReceivedInvitations invitations={receivedInvitations} />
      </EntryPage>
    );
  }
  if (applicationUnderReview) {
    return (
      <EntryPage>
        <UnderReview application={applicationUnderReview} />
      </EntryPage>
    );
  }
  return (
    <EntryPage>
      <EntryTitle title="아직 소속된 주최자가 없습니다">
        행사는 사람이 아니라 주최자(극단·동아리·팀)에 붙습니다. 새로 신청하거나, 받은 초대를 수락하세요.
      </EntryTitle>
      {rejectedApplication && <Rejected application={rejectedApplication} />}
      <Card>
        <div className="flex flex-wrap items-center justify-between gap-md">
          <div className="flex min-w-0 flex-1 flex-col gap-2xs">
            <h2 className="text-heading-small text-text-primary">새 주최자 신청</h2>
            <p className="text-body-small text-text-secondary">
              신청서를 내면 영업일 3일 안에 심사합니다. 승인되면 신청한 분이 소유자가 됩니다.
            </p>
          </div>
          <ButtonLink href={NEW_APPLICATION_PAGE} size="medium">
            신청서 쓰기
          </ButtonLink>
        </div>
      </Card>
      <ClosedOrganizers organizers={reopenableOrganizers} />
      <ReceivedInvitations invitations={receivedInvitations} />
    </EntryPage>
  );
}

/** 닫을 때 소유자였던 주최자. 새로 신청하지 않고 다시 열면 지난 행사와 이력이 이어진다 */
function ClosedOrganizers({ organizers }: { organizers: Home["reopenableOrganizers"] }) {
  if (organizers.length === 0) {
    return null;
  }
  return (
    <Card title="닫은 주최자">
      <ul className="flex flex-col gap-md">
        {organizers.map(({ organizerId, organizerName, closedAt }) => (
          <li key={organizerId} className="flex flex-wrap items-center justify-between gap-md">
            <div className="flex min-w-0 flex-1 flex-col gap-2xs">
              <p className="text-heading-small text-text-primary">{organizerName}</p>
              <p className="text-body-small text-text-secondary">
                {formatFullDate(closedAt)}에 닫음 · 다시 열면 지난 행사와 이력이 이어집니다
              </p>
            </div>
            <ButtonLink href={reopeningPage(organizerId)} variant="secondary" size="medium">
              다시 열기 신청
            </ButtonLink>
          </li>
        ))}
      </ul>
    </Card>
  );
}

function MoveToEvents({ organizerId }: { organizerId: number }) {
  const router = useRouter();

  useEffect(() => {
    router.replace(eventsPage(organizerId));
  }, [router, organizerId]);

  return <Loading />;
}

function Affiliations({ affiliations }: { affiliations: readonly Affiliation[] }) {
  return (
    <Card>
      <ul className="flex flex-col gap-md">
        {affiliations.map(({ organizerId, organizerName, role }) => (
          <li key={organizerId} className="flex items-center justify-between gap-md">
            <div className="min-w-0">
              <p className="truncate text-heading-small text-text-primary">{organizerName}</p>
              <p className="text-body-small text-text-secondary">{STAFF_ROLE_NAMES[role]}</p>
            </div>
            <ButtonLink href={eventsPage(organizerId)} variant="secondary" size="medium">
              내 행사 보기
            </ButtonLink>
          </li>
        ))}
      </ul>
    </Card>
  );
}

function UnderReview({ application }: { application: NonNullable<Home["applicationUnderReview"]> }) {
  return (
    <Card>
      <EmptyState
        icon={Hourglass}
        title="심사 중입니다"
        description={
          <p>
            {application.organizerName} · {formatMonthDayWeekday(application.submittedAt)} 신청. 영업일 3일 안에 결과를 이메일로 알려
            드립니다. 담당자 연락처로 전화를 드릴 수 있어요.
          </p>
        }
      />
    </Card>
  );
}

function Rejected({ application }: { application: NonNullable<Home["rejectedApplication"]> }) {
  return (
    <Banner
      tone="danger"
      title={`${application.organizerName} · ${formatMonthDayWeekday(application.submittedAt)} 신청이 반려되었습니다`}
    >
      <p>사유: {application.rejectionReason}</p>
      <p>
        내용을 고쳐{" "}
        <Link href={NEW_APPLICATION_PAGE} className="text-text-brand underline">
          다시 신청
        </Link>
        할 수 있습니다.
      </p>
    </Banner>
  );
}
