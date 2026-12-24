"use client";

import { keepPreviousData, useQuery } from "@tanstack/react-query";
import { EllipsisVertical, MailOpen, TicketCheck } from "lucide-react";
import { useState } from "react";
import {
  eventPartKey,
  getEventWizard,
  getSchedule,
  getStaffSeats,
  type EventPath,
  type EventSchedule,
  type EventWizard,
  type SessionStaffSeats,
} from "@/shared/event/organizerEventApi";
import { EventConsoleHeader } from "@/shared/layout/EventConsoleHeader";
import { QueryView } from "@/shared/layout/QueryView";
import { formatNumber } from "@/shared/lib/money";
import { formatSession } from "@/shared/lib/sessionTime";
import { eventsPage, issueInvitationsPage, staffSeatsPage } from "@/shared/navigation/organizerPages";
import { Badge } from "@/shared/ui/Badge";
import { Banner } from "@/shared/ui/Banner";
import { ButtonLink } from "@/shared/ui/Button";
import { EmptyState } from "@/shared/ui/EmptyState";
import { IconButton } from "@/shared/ui/IconButton";
import { Menu, type MenuItem } from "@/shared/ui/Menu";
import { Select } from "@/shared/ui/Select";
import { StatCard } from "@/shared/ui/StatCard";
import { Table, TableCell, TableRow, type Column } from "@/shared/ui/Table";
import { TextField } from "@/shared/ui/TextField";
import { DirectNotices } from "./DirectNotices";
import { getInvitations, type Invitation } from "./invitationApi";
import { DELIVERY_NAMES, describeInvitation, describePlaces, describeSessions, KIND_NAMES, liveTickets } from "./invitationText";
import { RecallDialog } from "./RecallDialog";
import { ResendDialog } from "./ResendDialog";
import { countStaffSeats } from "./staffSeatCounts";
import { useCopyLink } from "./useCopyLink";

const ALL_SESSIONS = "all";

type InvitationListScreenProps = { organizerId: string; eventId: string };

/** 관계자석 · 초대권 — 남은 관계자석과 발권한 초대권 */
export function InvitationListScreen({ organizerId, eventId }: InvitationListScreenProps) {
  const path = { organizerId: Number(organizerId), eventId: Number(eventId) };
  const event = useQuery({ queryKey: eventPartKey(path, "wizard"), queryFn: () => getEventWizard(path) });
  const schedule = useQuery({ queryKey: eventPartKey(path, "schedule"), queryFn: () => getSchedule(path) });
  const staffSeats = useQuery({ queryKey: eventPartKey(path, "staff-seats"), queryFn: () => getStaffSeats(path) });

  return (
    <QueryView query={event}>
      {(loadedEvent) =>
        loadedEvent.status === "DRAFT" ? (
          <NotOnSaleYet organizerId={path.organizerId} />
        ) : (
          <QueryView query={schedule}>
            {(loadedSchedule) => (
              <QueryView query={staffSeats}>
                {({ sessions }) => <Invitations path={path} event={loadedEvent} schedule={loadedSchedule} openSessions={sessions} />}
              </QueryView>
            )}
          </QueryView>
        )
      }
    </QueryView>
  );
}

function NotOnSaleYet({ organizerId }: { organizerId: number }) {
  return (
    <EmptyState
      icon={TicketCheck}
      title="판매를 시작한 뒤부터 초대권을 발권할 수 있습니다"
      description="아직 작성 중인 행사입니다."
      action={
        <ButtonLink href={eventsPage(organizerId)} variant="secondary" size="medium">
          내 행사로 가기
        </ButtonLink>
      }
    />
  );
}

type InvitationsProps = {
  path: EventPath;
  event: EventWizard;
  schedule: EventSchedule;
  /** 끝나지 않은 회차의 관계자석 */
  openSessions: SessionStaffSeats[];
};

function Invitations({ path, event, schedule, openSessions }: InvitationsProps) {
  const [chosenSession, setChosenSession] = useState(ALL_SESSIONS);
  const [keyword, setKeyword] = useState("");
  const all = useQuery(invitationsQuery(path, ""));
  const found = useQuery({ ...invitationsQuery(path, keyword.trim()), placeholderData: keepPreviousData });

  const sessions = schedule.dates.flatMap(({ date, sessions: ofDate }) => ofDate.map(({ sessionId, startTime }) => ({ sessionId, date, startTime })));
  const isChosen = ({ sessionId }: { sessionId: number }) => chosenSession === ALL_SESSIONS || String(sessionId) === chosenSession;
  const chosenOpenSessions = openSessions.filter(isChosen);

  return (
    <>
      <EventConsoleHeader
        organizerId={path.organizerId}
        event={event}
        schedule={schedule}
        tab="invitations"
        action={
          openSessions.length > 0 && (
            <ButtonLink href={issueInvitationsPage(path.organizerId, path.eventId)} size="medium">
              초대권 발권
            </ButtonLink>
          )
        }
      />
      <QueryView query={all}>
        {({ invitations, directNotices }) => (
          <div className="flex flex-col gap-xl">
            {directNotices.length > 0 && <DirectNotices path={path} notices={directNotices} />}
            {event.status === "AWAITING_OPEN" && (
              <Banner title="판매 대기 중에도 초대권을 발권할 수 있습니다">
                발권하면 그 초대권이 걸린 좌석·회차에는 예매가 열린 뒤와 같은 수정 제한이 걸립니다. 나머지는 계속 자유롭게 고칠 수 있습니다.
              </Banner>
            )}
            {chosenOpenSessions.length > 0 && (
              <StaffSeatStats
                openSessions={chosenOpenSessions}
                invitations={invitations.filter((invitation) => invitation.sessions.some(isChosen))}
                beforeOpen={event.status === "AWAITING_OPEN"}
              />
            )}
            <div className="flex flex-wrap items-end gap-md">
              {sessions.length > 1 && (
                <div className="w-full sm:w-[220px]">
                  <Select
                    size="medium"
                    label="회차"
                    value={chosenSession}
                    options={[
                      { value: ALL_SESSIONS, label: "전체 회차" },
                      ...sessions.map((session) => ({ value: String(session.sessionId), label: formatSession(session) })),
                    ]}
                    onChange={(change) => setChosenSession(change.target.value)}
                  />
                </div>
              )}
              {invitations.length > 0 && (
                <div className="w-full sm:w-[280px]">
                  <TextField
                    size="medium"
                    type="search"
                    label="받는 사람 찾기"
                    placeholder="기자석, ○○기업"
                    value={keyword}
                    onChange={(change) => setKeyword(change.target.value)}
                  />
                </div>
              )}
              {openSessions.length > 0 && (
                <div className="ms-auto">
                  <ButtonLink href={staffSeatsPage(path.organizerId, path.eventId)} variant="secondary" size="medium">
                    관계자석 정하기
                  </ButtonLink>
                </div>
              )}
            </div>
            {invitations.length === 0 ? (
              <EmptyState icon={MailOpen} title="아직 발권한 초대권이 없습니다" description="출연자 가족, 기자, 협력사에게 줄 자리를 정해 링크로 보냅니다." />
            ) : (
              <QueryView query={found}>
                {(list) => <InvitationTable path={path} invitations={list.invitations.filter((invitation) => invitation.sessions.some(isChosen))} showsSessions={sessions.length > 1} />}
              </QueryView>
            )}
            <p className="text-caption text-text-secondary">
              초대권은 결제·환불이 없고 매수 제한에 들어가지 않습니다. 판매 통계와 따로 셉니다. 회수된 줄은 회색으로 남습니다.
            </p>
          </div>
        )}
      </QueryView>
    </>
  );
}

function invitationsQuery(path: EventPath, keyword: string) {
  return { queryKey: [...eventPartKey(path, "invitations"), keyword], queryFn: () => getInvitations(path, keyword) };
}

type StaffSeatStatsProps = { openSessions: readonly SessionStaffSeats[]; invitations: readonly Invitation[]; beforeOpen: boolean };

function StaffSeatStats({ openSessions, invitations, beforeOpen }: StaffSeatStatsProps) {
  const { staff, remaining } = countStaffSeats(openSessions);
  const issuedOf = (kind: Invitation["kind"]) =>
    invitations.filter((invitation) => invitation.kind === kind).reduce((count, invitation) => count + liveTickets(invitation).length, 0);
  const [individual, group] = [issuedOf("INDIVIDUAL"), issuedOf("GROUP")];

  return (
    <div className="flex flex-col gap-md sm:flex-row">
      <StatCard
        label="관계자석"
        value={`${formatNumber(staff)}석`}
        caption={beforeOpen ? "판매 제외 좌석 · 오픈 전엔 여기서만 발권" : "판매 제외 좌석 · 예매 마감 뒤엔 남은 일반 좌석도 발권"}
      />
      <StatCard label="발권" value={`${formatNumber(individual + group)}장`} caption={`개별 ${formatNumber(individual)} · 단체 ${formatNumber(group)}`} />
      <StatCard label="남은 관계자석" value={`${formatNumber(remaining)}석`} caption="회수하면 다시 늘어납니다" />
    </div>
  );
}

const COLUMNS: readonly Column[] = [
  { label: "받는 사람 / 용도" },
  { label: "방식", width: "w-[72px]" },
  { label: "좌석", width: "w-[220px]" },
  { label: "전달", width: "w-[104px]" },
  { label: "상태", width: "w-[104px]" },
  { label: "메뉴", hidden: true, width: "w-[64px]" },
];

type OpenDialog = { kind: "recall" | "resend"; invitation: Invitation };

function InvitationTable({ path, invitations, showsSessions }: { path: EventPath; invitations: readonly Invitation[]; showsSessions: boolean }) {
  const [dialog, setDialog] = useState<OpenDialog>();
  const copyLink = useCopyLink();
  const close = () => setDialog(undefined);

  if (invitations.length === 0) {
    return <EmptyState icon={MailOpen} title="찾는 초대권이 없습니다" description="받는 사람이나 회차를 바꿔 보세요." />;
  }

  function menuOf(invitation: Invitation): MenuItem[] {
    const live = liveTickets(invitation);
    const recallable = live.some(({ status }) => status !== "PERFORMANCE_ENDED");
    return [
      ...(live.length > 0
        ? [
            { label: "링크 복사", onSelect: () => copyLink(invitation.link) },
            { label: "다시 보내기", onSelect: () => setDialog({ kind: "resend", invitation }) },
          ]
        : []),
      ...(recallable ? [{ label: "회수", onSelect: () => setDialog({ kind: "recall", invitation }) }] : []),
    ];
  }

  return (
    <>
      <Table label="초대권" columns={COLUMNS}>
        {invitations.map((invitation) => {
          const live = liveTickets(invitation);
          const items = menuOf(invitation);
          return (
            <TableRow key={invitation.invitationId}>
              <TableCell primary caption={describeInvitation(invitation)}>
                {live.length > 0 ? invitation.recipient : <span className="text-text-secondary">{invitation.recipient}</span>}
              </TableCell>
              <TableCell>{KIND_NAMES[invitation.kind]}</TableCell>
              <TableCell caption={showsSessions && describeSessions(invitation.sessions)}>
                {describePlaces((live.length > 0 ? live : invitation.tickets).map(({ label }) => label))}
              </TableCell>
              <TableCell>{live.length > 0 ? DELIVERY_NAMES[invitation.delivery] : "–"}</TableCell>
              <TableCell>
                <StatusBadge invitation={invitation} />
              </TableCell>
              <TableCell align="end">
                {items.length > 0 && (
                  <Menu
                    label={`${invitation.recipient} 메뉴`}
                    align="end"
                    items={items}
                    trigger={(button) => (
                      <IconButton
                        {...button}
                        size="small"
                        label={`${invitation.recipient} 메뉴`}
                        icon={<EllipsisVertical aria-hidden className="size-icon-md" />}
                      />
                    )}
                  />
                )}
              </TableCell>
            </TableRow>
          );
        })}
      </Table>
      {dialog?.kind === "recall" && <RecallDialog path={path} invitation={dialog.invitation} onClose={close} />}
      {dialog?.kind === "resend" && <ResendDialog path={path} invitation={dialog.invitation} onClose={close} />}
    </>
  );
}

function StatusBadge({ invitation }: { invitation: Invitation }) {
  const live = liveTickets(invitation);
  if (live.length === 0) {
    // 까닭은 받는 사람 아래에 적는다
    return <Badge>{invitation.tickets[0].statusLabel.split(" · ")[0]}</Badge>;
  }
  return live.every(({ status }) => status === "PERFORMANCE_ENDED") ? <Badge>{live[0].statusLabel}</Badge> : <Badge tone="success">발권됨</Badge>;
}
