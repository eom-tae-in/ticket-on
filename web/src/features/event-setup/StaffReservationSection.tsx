"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import { Plus } from "lucide-react";
import { useState } from "react";
import { ApiError } from "@/shared/api/ApiError";
import { formatNumber } from "@/shared/lib/money";
import { QueryView } from "@/shared/layout/QueryView";
import { Button } from "@/shared/ui/Button";
import { RadioField } from "@/shared/ui/RadioField";
import { RadioGroup } from "@/shared/ui/RadioGroup";
import { Table, TableCell, TableRow } from "@/shared/ui/Table";
import { TextField } from "@/shared/ui/TextField";
import { textOf } from "@/shared/lib/fieldValues";
import { CheckboxGroup } from "@/shared/ui/CheckboxGroup";
import {
  changeStaffReservation,
  eventKey,
  eventPartKey,
  getStaffSeats,
  type EventPath,
  type FloorPlan,
  type SessionStaffSeats,
  type Zone,
} from "./eventSetupApi";
import { FormDialog } from "@/shared/ui/FormDialog";
import { formatSession } from "@/shared/lib/sessionTime";
import { SectionNote, StepSection } from "./SetupFrame";

/** 수량형 구역의 관계자석 — 좌석이 없어 배치도에서 고르지 못하므로 수로 정한다. 수량형 구역이 없으면 보이지 않는다 */
export function StaffReservationSection({ path, zones, description }: { path: EventPath; zones: FloorPlan["zones"]; description: string }) {
  const quantityZones = zones.filter(({ kind }) => kind === "QUANTITY");
  const queryClient = useQueryClient();
  const staffSeats = useQuery({
    queryKey: eventPartKey(path, "staff-seats"),
    queryFn: () => getStaffSeats(path),
    enabled: quantityZones.length > 0,
  });
  const [editing, setEditing] = useState(false);

  if (quantityZones.length === 0) {
    return null;
  }
  return (
    <StepSection title="관계자석" description={description}>
      <QueryView query={staffSeats}>
        {({ sessions }) =>
          sessions.length === 0 ? (
            <SectionNote>2단계에서 회차를 넣으면 회차마다 정할 수 있습니다.</SectionNote>
          ) : (
            <>
              <ReservationTable zones={quantityZones} sessions={sessions} />
              <div>
                <Button
                  variant="secondary"
                  size="medium"
                  leadingIcon={<Plus aria-hidden className="size-icon-md" />}
                  onClick={() => setEditing(true)}
                >
                  관계자석 확보하기
                </Button>
              </div>
              {editing && (
                <ReservationDialog
                  zones={quantityZones}
                  sessions={sessions}
                  onSave={async (zoneId, count, sessionIds) => {
                    await changeStaffReservation(path, { zoneId, count, sessionIds: sessionIds.length === sessions.length ? undefined : sessionIds });
                    await queryClient.invalidateQueries({ queryKey: eventKey(path) });
                  }}
                  onClose={() => setEditing(false)}
                />
              )}
            </>
          )
        }
      </QueryView>
    </StepSection>
  );
}

type ReservationTableProps = { zones: readonly Zone[]; sessions: readonly SessionStaffSeats[] };

/** 확보한 회차만 한 줄씩 보이고 나머지는 한 줄로 묶는다 */
function ReservationTable({ zones, sessions }: ReservationTableProps) {
  const reserved = sessions.filter(({ quantityZones }) => quantityZones.some(({ staffReservedCount }) => staffReservedCount > 0));
  return (
    <Table label="회차별 관계자석" columns={[{ label: "회차" }, ...zones.map(({ name }) => ({ label: name, align: "end" as const }))]}>
      {reserved.map((session) => (
        <TableRow key={session.sessionId}>
          <TableCell>
            <span className="text-text-primary">{formatSession(session)}</span>
          </TableCell>
          {zones.map(({ zoneId }) => {
            const zone = session.quantityZones.find((each) => each.zoneId === zoneId);
            return (
              <TableCell key={zoneId} align="end">
                <span className="text-text-primary">{formatNumber(zone?.staffReservedCount ?? 0)}석</span>
                {!!zone?.invitedCount && ` · 발권 ${formatNumber(zone.invitedCount)}`}
              </TableCell>
            );
          })}
        </TableRow>
      ))}
      {reserved.length < sessions.length && (
        <TableRow>
          <TableCell>
            <span className="text-text-primary">{reserved.length > 0 ? "그 외 회차" : "모든 회차"}</span>
          </TableCell>
          {zones.map(({ zoneId }) => (
            <TableCell key={zoneId} align="end">
              없음
            </TableCell>
          ))}
        </TableRow>
      )}
    </Table>
  );
}

type ReservationDialogProps = ReservationTableProps & {
  onSave: (zoneId: number, count: number, sessionIds: number[]) => Promise<void>;
  onClose: () => void;
};

function ReservationDialog({ zones, sessions, onSave, onClose }: ReservationDialogProps) {
  const [zoneId, setZoneId] = useState(zones[0].zoneId);
  const [selected, setSelected] = useState<ReadonlySet<number>>(() => new Set(sessions.map(({ sessionId }) => sessionId)));

  return (
    <FormDialog
      title="관계자석 확보하기"
      submitLabel="확보하기"
      fieldOfCode={{ STAFF_RESERVATION_BELOW_INVITED: "count", STAFF_RESERVATION_EXCEEDS_REMAINING: "count" }}
      onSubmit={async (values) => {
        if (selected.size === 0) {
          throw ApiError.ofField("sessions", "회차를 골라 주세요.");
        }
        const count = textOf(values, "count").trim();
        if (count === "") {
          throw ApiError.ofField("count", "관계자석 수를 적어 주세요.");
        }
        await onSave(zoneId, Number(count), [...selected]);
      }}
      onClose={onClose}
    >
      {(fieldErrors) => (
        <>
          {zones.length > 1 && (
            <RadioGroup label="구역">
              {zones.map((zone) => (
                <RadioField key={zone.zoneId} name="zone" label={zone.name} checked={zoneId === zone.zoneId} onChange={() => setZoneId(zone.zoneId)} />
              ))}
            </RadioGroup>
          )}
          {sessions.length > 1 && (
            <CheckboxGroup
              label="회차"
              options={sessions.map((session) => ({ id: session.sessionId, label: formatSession(session) }))}
              selected={selected}
              onChange={setSelected}
              error={selected.size === 0 ? fieldErrors.sessions : undefined}
            />
          )}
          <TextField
            size="medium"
            type="number"
            min={0}
            label="관계자석 수"
            name="count"
            helper="회차마다 이만큼 관객에게 팔지 않습니다. 0을 적으면 모두 풉니다"
            error={fieldErrors.count}
          />
        </>
      )}
    </FormDialog>
  );
}
