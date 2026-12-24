/** "4열 5번", "4열 6번" → "4열 5–6번". 이어지지 않으면 "4열 5번, 7번", 열이 다르면 "4열 5번 · 5열 1번" */
export function summarizeSeatLabels(labels: readonly string[]): string {
  const rows = new Map<string, number[]>();
  for (const label of labels) {
    const [, row, number] = /^(.*?)(\d+)번$/.exec(label) ?? [];
    if (number === undefined) {
      return labels.join(", ");
    }
    rows.set(row, [...(rows.get(row) ?? []), Number(number)]);
  }
  return [...rows].map(([row, numbers]) => row + rangesOf(numbers).join(", ")).join(" · ");
}

function rangesOf(numbers: readonly number[]): string[] {
  const ranges: { first: number; last: number }[] = [];
  for (const number of numbers.toSorted((a, b) => a - b)) {
    const current = ranges.at(-1);
    if (current && current.last + 1 === number) {
      current.last = number;
    } else {
      ranges.push({ first: number, last: number });
    }
  }
  return ranges.map(({ first, last }) => (first === last ? `${first}번` : `${first}–${last}번`));
}
