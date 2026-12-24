import { formatMonthDay, formatTime } from "@/shared/lib/koreanTime";
import { formatDiscount, formatNumber } from "@/shared/lib/money";
import { Badge, type BadgeTone } from "@/shared/ui/Badge";
import { Table, TableCell, TableRow, type Column } from "@/shared/ui/Table";
import type { BookingStatus } from "./eventConsoleApi";

type EarlyBirdUse = BookingStatus["earlyBirds"][number];

const EARLY_BIRD_STATES: Record<EarlyBirdUse["status"], { name: string; tone: BadgeTone }> = {
  NOT_STARTED: { name: "시작 전", tone: "info" },
  OPEN: { name: "진행 중", tone: "success" },
  SOLD_OUT: { name: "소진", tone: "neutral" },
  ENDED: { name: "끝남", tone: "neutral" },
};
const EARLY_BIRD_COLUMNS: readonly Column[] = [
  { label: "조기예매", width: "min-w-[160px]" },
  { label: "상태", width: "w-[104px]" },
  { label: "나간 수량", align: "end", width: "w-[144px]" },
];
const COUPON_COLUMNS: readonly Column[] = [
  { label: "쿠폰", width: "min-w-[160px]" },
  { label: "할인", width: "w-[104px]" },
  { label: "쓴 횟수", align: "end", width: "w-[144px]" },
];

/** 조기예매와 쿠폰이 얼마나 나갔는지. 만들지 않은 것은 자리를 두지 않는다 */
export function DiscountUse({ earlyBirds, coupons }: Pick<BookingStatus, "earlyBirds" | "coupons">) {
  return (
    <>
      {earlyBirds.length > 0 && (
        <section aria-label="조기예매" className="flex flex-col gap-sm">
          <h2 className="text-heading-small text-text-primary">조기예매</h2>
          <Table label="조기예매 소진" columns={EARLY_BIRD_COLUMNS}>
            {earlyBirds.map(({ earlyBirdId, discount, startsAt, endsAt, status, quantity, claimedCount }) => (
              <TableRow key={earlyBirdId}>
                <TableCell primary caption={`${momentText(startsAt)} – ${momentText(endsAt)}`}>
                  {formatDiscount(discount)} 할인
                </TableCell>
                <TableCell>
                  <Badge tone={EARLY_BIRD_STATES[status].tone}>{EARLY_BIRD_STATES[status].name}</Badge>
                </TableCell>
                <TableCell align="end">
                  {quantity === undefined ? `${formatNumber(claimedCount)}장` : `${formatNumber(claimedCount)} / ${formatNumber(quantity)}장`}
                </TableCell>
              </TableRow>
            ))}
          </Table>
        </section>
      )}
      {coupons.length > 0 && (
        <section aria-label="쿠폰" className="flex flex-col gap-sm">
          <h2 className="text-heading-small text-text-primary">쿠폰</h2>
          <Table label="쿠폰 사용" columns={COUPON_COLUMNS}>
            {coupons.map(({ couponId, code, discount, usageLimit, usedCount }) => (
              <TableRow key={couponId}>
                <TableCell primary>{code}</TableCell>
                <TableCell>{formatDiscount(discount)}</TableCell>
                <TableCell align="end">
                  {formatNumber(usedCount)} / {formatNumber(usageLimit)}번
                </TableCell>
              </TableRow>
            ))}
          </Table>
        </section>
      )}
    </>
  );
}

/** 9/1 10:00 */
function momentText(moment: string): string {
  return `${formatMonthDay(moment)} ${formatTime(moment)}`;
}
