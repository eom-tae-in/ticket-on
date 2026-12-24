import { TextField } from "@/shared/ui/TextField";
import type { PostponementForm } from "./eventChangeApi";

type SessionTimeFieldsProps = {
  current: PostponementForm["current"];
  /** 칸 이름 앞에 붙일 것. 회차를 여럿 옮길 때 나눈다 */
  prefix?: string;
  fieldErrors: Readonly<Record<string, string>>;
};

/** 새 날짜와 시각. 종일형 회차는 날짜만 옮긴다 */
export function SessionTimeFields({ current, prefix = "", fieldErrors }: SessionTimeFieldsProps) {
  const field = (name: "date" | "startTime" | "endTime") => ({
    size: "medium" as const,
    name: `${prefix}${name}`,
    error: fieldErrors[`${prefix}${name}`],
  });
  return (
    <div className="grid items-start gap-md md:grid-cols-3">
      <TextField {...field("date")} type="date" label="새 날짜" />
      {current.startTime && (
        <>
          <TextField {...field("startTime")} type="time" label="새 시작 시각" defaultValue={current.startTime.slice(0, 5)} />
          <TextField {...field("endTime")} type="time" label="새 종료 (선택)" defaultValue={current.endTime?.slice(0, 5) ?? ""} />
        </>
      )}
    </div>
  );
}
