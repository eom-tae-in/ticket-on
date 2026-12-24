"use client";

import { useQueryClient } from "@tanstack/react-query";
import { eventKey, type EventPath } from "@/shared/event/organizerEventApi";
import { textOf } from "@/shared/lib/fieldValues";
import { FormDialog } from "@/shared/ui/FormDialog";
import { TextField } from "@/shared/ui/TextField";
import { useToast } from "@/shared/ui/Toast";
import { pauseSales } from "./eventConsoleApi";

/** 판매를 잠시 멈추기 — 다시 열 수 있어 위험한 버튼 모양으로 두지 않는다 */
export function PauseSalesDialog({ event, onClose }: { event: EventPath; onClose: () => void }) {
  const queryClient = useQueryClient();
  const showToast = useToast();

  async function pause(values: FormData) {
    await pauseSales(event, textOf(values, "reason").trim() || null);
    await queryClient.invalidateQueries({ queryKey: eventKey(event) });
    showToast("판매를 멈췄습니다", "success");
  }

  return (
    <FormDialog title="판매를 잠시 멈출까요?" submitLabel="판매 중단" cancelLabel="닫기" onSubmit={pause} onClose={onClose}>
      {(fieldErrors) => (
        <>
          <p>새 예매와 예매 변경만 막힙니다. 이미 산 표와 취소는 그대로입니다.</p>
          <TextField
            size="medium"
            label="사유 (선택)"
            name="reason"
            maxLength={50}
            autoComplete="off"
            placeholder="음향 장비를 점검하고 있습니다"
            helper="행사 페이지에 보입니다"
            error={fieldErrors.reason}
          />
        </>
      )}
    </FormDialog>
  );
}
