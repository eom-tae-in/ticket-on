"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import { DoorOpen, Pencil, Plus, Trash2 } from "lucide-react";
import { useState } from "react";
import { QueryView } from "@/shared/layout/QueryView";
import { textOf } from "@/shared/lib/fieldValues";
import { useAction } from "@/shared/lib/useAction";
import { Button } from "@/shared/ui/Button";
import { IconButton } from "@/shared/ui/IconButton";
import { TextField } from "@/shared/ui/TextField";
import type { StepProps } from "./EventSetup";
import { addEntrance, eventKey, eventPartKey, getEntrances, removeEntrance, renameEntrance, type Entrance } from "./eventSetupApi";
import { FormDialog } from "./FormDialog";
import { SetupFrame, StepSection, StepTitle } from "./SetupFrame";

/** 6단계 입구 */
export function EntranceStep({ path, wizard }: StepProps) {
  const queryClient = useQueryClient();
  const entrances = useQuery({ queryKey: eventPartKey(path, "entrances"), queryFn: () => getEntrances(path) });
  const [editing, setEditing] = useState<Entrance | "new">();
  const reload = () => queryClient.invalidateQueries({ queryKey: eventKey(path) });

  const remove = useAction(async ({ entranceId }: Entrance) => {
    await removeEntrance({ ...path, entranceId });
    await reload();
  });

  async function save(values: FormData) {
    const name = textOf(values, "name");
    if (editing === "new") {
      await addEntrance(path, name);
    } else if (editing) {
      await renameEntrance({ ...path, entranceId: editing.entranceId }, name);
    }
    await reload();
  }

  return (
    <SetupFrame
      organizerId={path.organizerId}
      wizard={wizard}
      step="ENTRANCES_AND_CHECKIN_ACCOUNTS"
      saving={remove.pending}
      footnote="판매 시작 뒤에도 바꿀 수 있습니다"
    >
      <div className="flex flex-col gap-3xl">
        <StepTitle title="입구">판매를 시작한 뒤에도, 공연 당일에도 고칠 수 있습니다.</StepTitle>
        <StepSection title="입구 목록" description="검표하는 사람이 기기마다 고르고, 입장 현황에서 입구별로 셉니다.">
          <QueryView query={entrances}>
            {(list) =>
              list.length > 0 ? (
                <ul className="rounded-lg border border-border-default">
                  {list.map((entrance) => (
                    <li
                      key={entrance.entranceId}
                      className="flex min-h-[52px] items-center gap-sm border-t border-border-subtle px-md first:border-t-0"
                    >
                      <DoorOpen aria-hidden className="size-icon-md shrink-0 text-icon-secondary" />
                      <span className="min-w-0 flex-1 truncate text-body-medium text-text-primary">{entrance.name}</span>
                      <IconButton
                        size="small"
                        label={`${entrance.name} 이름 바꾸기`}
                        icon={<Pencil aria-hidden className="size-icon-md" />}
                        onClick={() => setEditing(entrance)}
                      />
                      <IconButton
                        size="small"
                        label={`${entrance.name} 지우기`}
                        icon={<Trash2 aria-hidden className="size-icon-md" />}
                        onClick={() => remove.run(entrance)}
                      />
                    </li>
                  ))}
                </ul>
              ) : (
                <p className="rounded-lg border border-border-default bg-bg-subtle p-md text-body-small text-text-secondary">
                  아직 입구가 없습니다. 정문, 2층 입구처럼 검표할 자리를 적어 주세요.
                </p>
              )
            }
          </QueryView>
          <div>
            <Button
              variant="secondary"
              size="medium"
              leadingIcon={<Plus aria-hidden className="size-icon-md" />}
              onClick={() => setEditing("new")}
            >
              입구 추가
            </Button>
          </div>
        </StepSection>
      </div>
      {editing && (
        <FormDialog
          title={editing === "new" ? "입구 추가" : "입구 이름 바꾸기"}
          submitLabel={editing === "new" ? "추가하기" : "바꾸기"}
          onSubmit={save}
          onClose={() => setEditing(undefined)}
          fieldOfCode={{ ENTRANCE_NAME_ALREADY_TAKEN: "name" }}
        >
          {(fieldErrors) => (
            <TextField
              size="medium"
              label="입구 이름"
              name="name"
              maxLength={20}
              autoFocus
              placeholder="정문"
              defaultValue={editing === "new" ? "" : editing.name}
              error={fieldErrors.name}
            />
          )}
        </FormDialog>
      )}
    </SetupFrame>
  );
}
