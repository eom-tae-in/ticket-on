"use client";

import { useId, type ReactNode } from "react";
import { useSubmit } from "@/shared/lib/useSubmit";
import { Button } from "./Button";
import { Dialog } from "./Dialog";
import { Form } from "./Form";
import { FormError } from "./FormError";

type FormDialogProps = {
  title: string;
  /** 보내기 버튼 글자 — 동사로 쓴다 */
  submitLabel: string;
  /** 처음 창을 연 까닭이 [취소]와 헷갈리면 다른 글자를 쓴다 */
  cancelLabel?: string;
  /** 되돌릴 수 없는 일이면 danger */
  submitVariant?: "primary" | "danger";
  /** 성공하면 창이 닫힌다 */
  onSubmit: (values: FormData) => Promise<void>;
  onClose: () => void;
  onValuesChange?: (values: FormData) => void;
  /** 특정 칸 때문에 난 오류를 그 칸 아래에 보인다 — 서버 오류 코드 → 칸 이름 */
  fieldOfCode?: Readonly<Record<string, string>>;
  children: (fieldErrors: Readonly<Record<string, string>>) => ReactNode;
};

/** 입력 칸이 있는 창. 여는 동안만 그린다 — 다시 열면 처음 값에서 시작한다 */
export function FormDialog({ title, submitLabel, cancelLabel = "취소", submitVariant, onSubmit, onClose, onValuesChange, fieldOfCode, children }: FormDialogProps) {
  const formId = useId();
  const { submit, pending, fieldErrors, formError } = useSubmit(
    async (values: FormData) => {
      await onSubmit(values);
      onClose();
    },
    { fieldOfCode },
  );

  return (
    <Dialog
      open
      title={title}
      onClose={onClose}
      actions={
        <>
          <Button variant="secondary" size="medium" onClick={onClose}>
            {cancelLabel}
          </Button>
          <Button type="submit" form={formId} variant={submitVariant} size="medium" pending={pending}>
            {submitLabel}
          </Button>
        </>
      }
    >
      <Form id={formId} onSubmit={submit} onValuesChange={onValuesChange} fieldErrors={fieldErrors} className="flex flex-col gap-md">
        {children(fieldErrors)}
        <FormError error={formError} />
      </Form>
    </Dialog>
  );
}
