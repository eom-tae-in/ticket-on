import { describe, expect, it } from "vitest";
import { DATE_FORMAT, formatDigits, formatDigitsInput, PHONE_NUMBER_FORMAT, toIsoDate } from "./digits";

describe("숫자 칸의 모양", () => {
  it.each([
    ["", ""],
    ["010", "010"],
    ["0101", "010-1"],
    ["01012345678", "010-1234-5678"],
    ["010 1234 56789", "010-1234-5678"],
  ])("전화번호 %j → %j", (text, expected) => {
    expect(formatDigits(text, PHONE_NUMBER_FORMAT)).toBe(expected);
  });

  it("날짜는 서버에 보낼 때 하이픈으로 잇는다", () => {
    expect(formatDigits("19960509", DATE_FORMAT)).toBe("1996. 05. 09");
    expect(toIsoDate("1996. 05. 09")).toBe("1996-05-09");
  });

  it("가운데를 고쳐도 커서가 고친 자리에 남는다", () => {
    const input = document.createElement("input");
    input.value = "010-91234-5678";
    input.setSelectionRange(5, 5);

    formatDigitsInput(input, PHONE_NUMBER_FORMAT);

    expect(input.value).toBe("010-9123-4567");
    expect(input.selectionStart).toBe(5);
  });
});
