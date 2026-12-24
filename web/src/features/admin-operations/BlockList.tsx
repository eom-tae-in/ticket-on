"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import { ShieldCheck } from "lucide-react";
import Link from "next/link";
import { useState, type ReactNode } from "react";
import { useIsSuperAdmin } from "@/shared/admin/useAdminAccount";
import { QueryView } from "@/shared/layout/QueryView";
import { formatPastDate } from "@/shared/lib/koreanTime";
import { organizerDossierPage } from "@/shared/navigation/adminPages";
import { Badge, type BadgeTone } from "@/shared/ui/Badge";
import { Button } from "@/shared/ui/Button";
import { Chip } from "@/shared/ui/Chip";
import { EmptyState } from "@/shared/ui/EmptyState";
import { FormDialog } from "@/shared/ui/FormDialog";
import { PageHeader } from "@/shared/ui/PageHeader";
import { Table, TableCell, TableRow } from "@/shared/ui/Table";
import { useToast } from "@/shared/ui/Toast";
import { BLOCK_LIST_KEY, getBlockList, liftStaffBlock, type BlockList as Blocks } from "./operationsApi";

const COLUMNS = [
  { label: "이름" },
  { label: "구분", width: "w-[120px]" },
  { label: "연락처", width: "w-[260px]" },
  { label: "차단한 날", width: "w-[140px]" },
  { label: "해제", hidden: true, width: "w-[120px]" },
];

type Kind = "주최자" | "운영진" | "관객 번호";
type BlockedStaff = Blocks["staff"][number];
type Entry = { key: string; kind: Kind; name: ReactNode; caption?: string; contact: ReactNode; blockedOn: string; staff?: BlockedStaff };

const TONES: Record<Kind, BadgeTone> = { 주최자: "danger", 운영진: "warning", "관객 번호": "neutral" };

/** 차단 목록 — 주최자 신청을 심사할 때 이름과 연락처를 사람이 대조한다 */
export function BlockList() {
  const blocks = useQuery({ queryKey: BLOCK_LIST_KEY, queryFn: getBlockList, refetchOnMount: "always" });
  return (
    <>
      <PageHeader title="차단 목록" description="주최자 신청을 심사할 때 이름과 연락처를 대조합니다" />
      <QueryView query={blocks}>{(data) => <BlockListView entries={entriesOf(data)} />}</QueryView>
    </>
  );
}

function BlockListView({ entries }: { entries: readonly Entry[] }) {
  const superAdmin = useIsSuperAdmin();
  const [kind, setKind] = useState<Kind>();
  const [lifting, setLifting] = useState<BlockedStaff>();
  const shown = entries.filter((entry) => !kind || entry.kind === kind);

  return (
    <div className="flex flex-col gap-xl">
      <div className="flex flex-wrap gap-x-xs">
        <Chip selected={!kind} onClick={() => setKind(undefined)}>
          전체 {entries.length}
        </Chip>
        {(Object.keys(TONES) as Kind[]).map((name) => (
          <Chip key={name} selected={kind === name} onClick={() => setKind(name)}>
            {name} {entries.filter((entry) => entry.kind === name).length}
          </Chip>
        ))}
      </div>
      {shown.length === 0 ? (
        <EmptyState icon={ShieldCheck} title="차단한 사람이 없습니다" />
      ) : (
        <Table label="차단 목록" columns={COLUMNS}>
          {shown.map((entry) => (
            <TableRow key={entry.key}>
              <TableCell primary caption={entry.caption}>
                {entry.name}
              </TableCell>
              <TableCell>
                <Badge tone={TONES[entry.kind]}>{entry.kind}</Badge>
              </TableCell>
              <TableCell>{entry.contact}</TableCell>
              <TableCell>{formatPastDate(entry.blockedOn)}</TableCell>
              <TableCell align="end">
                {/* 영구 정지한 주최자와 이용 정지로 막힌 번호는 여기서 풀지 않는다 */}
                {entry.staff && superAdmin && (
                  <Button variant="tertiary" size="medium" onClick={() => setLifting(entry.staff)}>
                    차단 해제
                  </Button>
                )}
              </TableCell>
            </TableRow>
          ))}
        </Table>
      )}
      {lifting && <LiftDialog staff={lifting} onClose={() => setLifting(undefined)} />}
    </div>
  );
}

function LiftDialog({ staff: { blockId, name }, onClose }: { staff: BlockedStaff; onClose: () => void }) {
  const queryClient = useQueryClient();
  const showToast = useToast();
  return (
    <FormDialog
      title={`${name} 님의 차단을 풀까요?`}
      submitLabel="차단 해제"
      onClose={onClose}
      onSubmit={async () => {
        await liftStaffBlock(blockId);
        await queryClient.invalidateQueries({ queryKey: BLOCK_LIST_KEY });
        showToast(`${name} 님의 차단을 풀었습니다`, "success");
      }}
    >
      {() => (
        <p>잘못 차단했을 때만 풉니다. 다시 주최자를 신청하고 운영진 초대를 받을 수 있습니다. 영구 정지한 주최자는 다시 열리지 않습니다.</p>
      )}
    </FormDialog>
  );
}

/** 최근에 차단한 것부터 */
function entriesOf({ organizers, staff, phoneNumbers }: Blocks): Entry[] {
  const entries: Entry[] = [
    ...organizers.map(({ organizerId, name, reason, contactPhone, contactEmail, blockedOn }) => ({
      key: `organizer-${organizerId}`,
      kind: "주최자" as const,
      name: (
        <Link href={organizerDossierPage(organizerId)} className="hover:underline">
          {name}
        </Link>
      ),
      caption: `영구 정지 · ${reason}`,
      contact: <Contact lines={[contactPhone, contactEmail]} />,
      blockedOn,
    })),
    ...staff.map((person) => ({
      key: `staff-${person.blockId}`,
      kind: "운영진" as const,
      name: person.name,
      caption: `${person.organizerName}의 ${person.owner ? "소유자" : "운영자"}`,
      contact: person.email,
      blockedOn: person.blockedOn,
      staff: person,
    })),
    ...phoneNumbers.map(({ phoneNumber, blockedOn }) => ({
      key: `phone-${phoneNumber}`,
      kind: "관객 번호" as const,
      name: "이용 정지 후 탈퇴",
      contact: phoneNumber,
      blockedOn,
    })),
  ];
  return entries.toSorted((left, right) => right.blockedOn.localeCompare(left.blockedOn));
}

function Contact({ lines }: { lines: readonly string[] }) {
  return lines.map((line) => (
    <span key={line} className="block">
      {line}
    </span>
  ));
}
