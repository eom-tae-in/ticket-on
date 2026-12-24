import type { Seat, SeatBlock } from "@/shared/event/organizerEventApi";

/** 4~7번처럼 이어진 번호를 묶는다. [4,5,6,7,9] → "4–7, 9" */
export function ranges(numbers: readonly number[]): string {
  const sorted = [...numbers].sort((left, right) => left - right);
  const groups: [number, number][] = [];
  for (const number of sorted) {
    const last = groups.at(-1);
    if (last && number === last[1] + 1) {
      last[1] = number;
    } else {
      groups.push([number, number]);
    }
  }
  return groups.map(([start, end]) => (start === end ? `${start}` : `${start}–${end}`)).join(", ");
}

/** 고른 좌석의 자리 — "1열 4–7번, 2열 5–6번". 블록이 여럿이면 블록 이름을 붙인다. 온전히 다 고른 열은 묶는다 */
export function describeSeats(blocks: readonly SeatBlock[], selected: ReadonlySet<number>): string {
  return blocks
    .flatMap((block) => {
      const rows = new Map<number, Seat[]>();
      for (const seat of block.seats) {
        if (selected.has(seat.seatId)) {
          rows.set(seat.row, [...(rows.get(seat.row) ?? []), seat]);
        }
      }
      if (rows.size === 0) {
        return [];
      }
      const isWhole = (seats: Seat[]) => seats.length === block.columns;
      const wholeRows = [...rows].filter(([, seats]) => isWhole(seats)).map(([row]) => row);
      const parts = [
        ...(wholeRows.length > 0 ? [`${ranges(wholeRows)}열 전체`] : []),
        ...[...rows].filter(([, seats]) => !isWhole(seats)).map(([row, seats]) => `${row}열 ${ranges(seats.map(({ number }) => number))}번`),
      ];
      return [`${blocks.length > 1 ? `${block.name} ` : ""}${parts.join(", ")}`];
    })
    .join(" · ");
}

/** 구역이 어느 열에 걸쳐 있는지 — "1–6열". 블록이 여럿이면 열 번호만으로는 알 수 없어 비운다 */
export function rowsOfZone(blocks: readonly SeatBlock[], zoneId: number): string | undefined {
  if (blocks.length !== 1) {
    return undefined;
  }
  const rows = new Set(blocks[0].seats.filter((seat) => seat.active && seat.zoneId === zoneId).map(({ row }) => row));
  return rows.size > 0 ? `${ranges([...rows])}열` : undefined;
}
