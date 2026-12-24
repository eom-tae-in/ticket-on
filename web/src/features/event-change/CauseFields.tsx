import { RadioField } from "@/shared/ui/RadioField";
import { RadioGroup } from "@/shared/ui/RadioGroup";
import { TextArea } from "@/shared/ui/TextArea";
import type { Cause } from "./eventChangeApi";

export const ORGANIZER_CAUSE: Cause = "ORGANIZER_CIRCUMSTANCES";

type CauseFieldsProps = {
  cause: Cause;
  onCauseChange: (cause: Cause) => void;
  explanation: string;
  onExplanationChange: (explanation: string) => void;
  error?: string;
};

/** 사유 — 배상을 할지가 달라진다. 불가항력은 무슨 일이었는지 적어야 관리자가 확인한다 */
export function CauseFields({ cause, onCauseChange, explanation, onExplanationChange, error }: CauseFieldsProps) {
  const field = (value: Cause) => ({ name: "cause", value, checked: cause === value, onChange: () => onCauseChange(value) });
  return (
    <>
      <RadioGroup label="사유" stacked>
        <RadioField {...field(ORGANIZER_CAUSE)} label="주최자 사정" description="환불과 함께 10%를 배상합니다" />
        <RadioField
          {...field("FORCE_MAJEURE")}
          label="불가항력"
          description="천재지변, 정부의 공연 금지. 배상은 관리자가 확인한 뒤 정합니다"
        />
      </RadioGroup>
      {cause === "FORCE_MAJEURE" && (
        <TextArea
          label="무슨 일이 있었나요?"
          helper="관리자가 이 글을 보고 배상을 정합니다. 200자까지"
          maxLength={200}
          value={explanation}
          onChange={(event) => onExplanationChange(event.target.value)}
          error={error}
        />
      )}
    </>
  );
}
