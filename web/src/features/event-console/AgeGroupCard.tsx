"use client";

import { useState } from "react";
import { Card } from "@/shared/layout/Card";
import { formatNumber } from "@/shared/lib/money";
import { ProgressBar } from "@/shared/ui/ProgressBar";
import { Select } from "@/shared/ui/Select";
import { scopeOptions, WHOLE_EVENT } from "./bookingStatusText";
import type { BookerAgeGroups, BookingStatus } from "./eventConsoleApi";

const AGE_GROUPS: readonly { label: string; percentOf: (groups: BookerAgeGroups) => number }[] = [
  { label: "10대", percentOf: ({ teensPercent }) => teensPercent },
  { label: "20대", percentOf: ({ twentiesPercent }) => twentiesPercent },
  { label: "30대", percentOf: ({ thirtiesPercent }) => thirtiesPercent },
  { label: "40대", percentOf: ({ fortiesPercent }) => fortiesPercent },
  { label: "50대 이상", percentOf: ({ fiftiesAndOverPercent }) => fiftiesAndOverPercent },
];

/** 예매자 연령대 — 예매자가 적으면 서버가 비율을 주지 않는다 */
export function AgeGroupCard({ status }: { status: BookingStatus }) {
  const [scope, setScope] = useState(WHOLE_EVENT);
  const { ageGroups } = status.sessions.find(({ sessionId }) => String(sessionId) === scope) ?? status;

  return (
    <Card title="예매자 연령대">
      {status.sessions.length > 1 && (
        <Select
          size="medium"
          label="연령대를 볼 회차"
          labelHidden
          value={scope}
          options={scopeOptions(status.sessions)}
          onChange={(event) => setScope(event.target.value)}
        />
      )}
      {ageGroups ? (
        <>
          <p className="text-caption text-text-secondary">예매자 {formatNumber(ageGroups.bookerCount)}명 기준</p>
          <dl className="flex flex-col gap-sm">
            {AGE_GROUPS.map(({ label, percentOf }) => (
              <div key={label} className="flex items-center gap-sm text-body-small text-text-secondary">
                <dt className="w-[64px] shrink-0">{label}</dt>
                <dd className="flex min-w-0 flex-1 items-center gap-sm">
                  <ProgressBar label={`${label} 비율`} value={percentOf(ageGroups)} max={100} />
                  <span className="w-[40px] shrink-0 text-end text-text-primary tabular-nums">{percentOf(ageGroups)}%</span>
                </dd>
              </div>
            ))}
          </dl>
        </>
      ) : (
        <p className="text-body-medium text-text-primary">아직 예매자가 30명이 안 됩니다.</p>
      )}
      <p className="text-caption text-text-secondary">
        예매한 분이 직접 입력한 생년월일 기준입니다. 함께 온 일행과 초대권은 포함되지 않습니다. 예매자가 30명 미만이면 표시하지 않습니다.
      </p>
    </Card>
  );
}
