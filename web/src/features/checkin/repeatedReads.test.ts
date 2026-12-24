import { expect, it } from "vitest";
import { createReadFilter } from "./repeatedReads";

it("앞에 대고 있는 QR은 한 번만 찍고, 치웠다가 다시 대면 새로 찍는다", () => {
  let now = 10_000;
  const reads = createReadFilter(() => now);

  expect(reads.isNew("가")).toBe(true);
  for (let count = 0; count < 30; count++) {
    now += 200;
    expect(reads.isNew("가")).toBe(false);
  }
  expect(reads.isNew("나")).toBe(true);
  expect(reads.isNew("가")).toBe(true);
  now += 2000;
  expect(reads.isNew("가")).toBe(true);
});

it("보내지 못한 QR은 바로 다시 찍는다", () => {
  const reads = createReadFilter(() => 0);
  reads.isNew("가");
  reads.forget();
  expect(reads.isNew("가")).toBe(true);
});
