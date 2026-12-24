"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import { EllipsisVertical, Plus } from "lucide-react";
import { useState } from "react";
import { CheckinAccountPanel } from "@/shared/checkin/CheckinAccountPanel";
import { getEntrances, removeEntrance, type Entrance } from "@/shared/checkin/checkinSetupApi";
import { EntranceDialog } from "@/shared/checkin/EntranceDialog";
import { eventPartKey, type EventPath } from "@/shared/event/organizerEventApi";
import { Card } from "@/shared/layout/Card";
import { QueryView } from "@/shared/layout/QueryView";
import { formatNumber } from "@/shared/lib/money";
import { useAction } from "@/shared/lib/useAction";
import { Button } from "@/shared/ui/Button";
import { IconButton } from "@/shared/ui/IconButton";
import { Menu } from "@/shared/ui/Menu";
import { Table, TableCell, TableRow, type Column } from "@/shared/ui/Table";
import { getTodayEntrances } from "./eventConsoleApi";
import { EventConsoleFrame } from "@/shared/layout/EventConsoleFrame";

const COLUMNS: readonly Column[] = [
  { label: "입구" },
  { label: "오늘 입장", width: "w-[180px]" },
  { label: "메뉴", hidden: true, width: "w-[64px]" },
];

/** 검표 — 검표 계정과 입구. 공연 당일에도 고칠 수 있다 */
export function CheckinTab({ event }: { event: EventPath }) {
  const queryClient = useQueryClient();
  const entrances = useQuery({ queryKey: eventPartKey(event, "entrances"), queryFn: () => getEntrances(event) });
  const today = useQuery({ queryKey: eventPartKey(event, "today-entrances"), queryFn: () => getTodayEntrances(event), refetchInterval: 30_000 });
  const [editing, setEditing] = useState<Entrance | "new">();
  const reload = () => queryClient.invalidateQueries({ queryKey: eventPartKey(event, "entrances") });
  const remove = useAction(async ({ entranceId }: Entrance) => {
    await removeEntrance({ ...event, entranceId });
    await reload();
  });

  return (
    <EventConsoleFrame event={event} tab="checkin">
      <div className="flex flex-col items-start gap-xl *:max-w-full">
        <div className="w-[720px]">
          <Card title="검표 계정">
            <CheckinAccountPanel event={event} />
          </Card>
        </div>
        <div className="w-full">
          <QueryView query={entrances}>
            {(list) =>
              list.length > 0 ? (
                <Table label="입구" columns={COLUMNS}>
                  {list.map((entrance) => (
                    <TableRow key={entrance.entranceId}>
                      <TableCell primary>{entrance.name}</TableCell>
                      <TableCell>{today.data ? `${formatNumber(today.data.get(entrance.entranceId) ?? 0)}명` : "–"}</TableCell>
                      <TableCell align="end">
                        <Menu
                          label={`${entrance.name} 메뉴`}
                          align="end"
                          items={[
                            { label: "이름 바꾸기", onSelect: () => setEditing(entrance) },
                            { label: "지우기", onSelect: () => remove.run(entrance) },
                          ]}
                          trigger={(button) => (
                            <IconButton
                              {...button}
                              size="small"
                              label={`${entrance.name} 메뉴`}
                              icon={<EllipsisVertical aria-hidden className="size-icon-md" />}
                            />
                          )}
                        />
                      </TableCell>
                    </TableRow>
                  ))}
                </Table>
              ) : (
                <p className="text-body-small text-text-secondary">아직 입구가 없습니다. 입구가 있어야 검표를 시작할 수 있습니다.</p>
              )
            }
          </QueryView>
        </div>
        <Button
          variant="secondary"
          size="medium"
          leadingIcon={<Plus aria-hidden className="size-icon-md" />}
          onClick={() => setEditing("new")}
        >
          입구 추가
        </Button>
      </div>
      {editing && (
        <EntranceDialog
          event={event}
          entrance={editing === "new" ? undefined : editing}
          onSaved={reload}
          onClose={() => setEditing(undefined)}
        />
      )}
    </EventConsoleFrame>
  );
}
