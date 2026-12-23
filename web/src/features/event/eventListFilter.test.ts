import { describe, expect, it } from "vitest";
import { eventListFilterOf, eventListHref } from "./eventListFilter";

describe("행사 목록에서 고른 것과 주소", () => {
  it("주소에서 읽은 것을 다시 주소로 바꾸면 같다", () => {
    const filter = eventListFilterOf({ keyword: "재즈", type: "PERFORMANCE", category: "콘서트", sort: "NEWEST", page: "3" });

    expect(filter).toEqual({ keyword: "재즈", type: "PERFORMANCE", category: "콘서트", sort: "NEWEST", page: 3 });
    expect(eventListHref(filter, { page: 3 })).toBe("/?keyword=%EC%9E%AC%EC%A6%88&type=PERFORMANCE&category=%EC%BD%98%EC%84%9C%ED%8A%B8&sort=NEWEST&page=3");
  });

  it("모르는 값은 고르지 않은 것으로 본다", () => {
    expect(eventListFilterOf({ type: "toString", sort: "POPULAR", page: "-1", category: "연극" })).toEqual({
      type: undefined,
      category: undefined,
      keyword: undefined,
      sort: "SESSION_DATE",
      page: 1,
    });
  });

  it("거르기를 바꾸면 첫 쪽으로 가고, 기본값은 주소에 남기지 않는다", () => {
    const filter = eventListFilterOf({ type: "PERFORMANCE", page: "3" });

    expect(eventListHref(filter, { type: undefined })).toBe("/");
    expect(eventListHref(filter, { type: "FESTIVAL" })).toBe("/?type=FESTIVAL");
  });
});
