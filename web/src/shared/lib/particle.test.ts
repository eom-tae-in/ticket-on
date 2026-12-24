import { expect, it } from "vitest";
import { withObjectParticle } from "./particle";

it("받침에 맞춰 을 · 를을 붙인다", () => {
  expect(withObjectParticle("소개")).toBe("소개를");
  expect(withObjectParticle("회차의 출연")).toBe("회차의 출연을");
  expect(withObjectParticle("SNS")).toBe("SNS를");
});
