"use client";

import type { EventPath } from "@/shared/event/organizerEventApi";
import { textOf } from "@/shared/lib/fieldValues";
import { FormDialog } from "@/shared/ui/FormDialog";
import { TextField } from "@/shared/ui/TextField";
import { addEntrance, renameEntrance, type Entrance } from "./checkinSetupApi";

type EntranceDialogProps = {
  event: EventPath;
  /** 이름을 바꿀 입구. 없으면 새로 더한다 */
  entrance?: Entrance;
  onSaved: () => Promise<void>;
  onClose: () => void;
};

/** 입구 추가와 이름 바꾸기 */
export function EntranceDialog({ event, entrance, onSaved, onClose }: EntranceDialogProps) {
  async function save(values: FormData) {
    const name = textOf(values, "name");
    if (entrance) {
      await renameEntrance({ ...event, entranceId: entrance.entranceId }, name);
    } else {
      await addEntrance(event, name);
    }
    await onSaved();
  }

  return (
    <FormDialog
      title={entrance ? "입구 이름 바꾸기" : "입구 추가"}
      submitLabel={entrance ? "바꾸기" : "추가하기"}
      onSubmit={save}
      onClose={onClose}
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
          defaultValue={entrance?.name ?? ""}
          error={fieldErrors.name}
        />
      )}
    </FormDialog>
  );
}
