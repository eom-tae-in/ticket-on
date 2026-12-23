import type { paths } from "@/shared/api/schema";
import { singleValue } from "@/shared/navigation/searchParams";

type EventListQuery = NonNullable<paths["/api/public/events"]["get"]["parameters"]["query"]>;

export type EventType = NonNullable<EventListQuery["type"]>;
export type EventSort = NonNullable<EventListQuery["sort"]>;

export const EVENT_TYPES: Record<EventType, string> = { PERFORMANCE: "공연", EXHIBITION: "전시", FESTIVAL: "페스티벌" };
export const EVENT_SORTS: Record<EventSort, string> = { SESSION_DATE: "공연일순", NEWEST: "최신 등록순" };

/** 목록에서 고른 것. 주소에 그대로 남아 링크를 나누거나 뒤로 가도 같은 목록이 보인다 */
export type EventListFilter = {
  type?: EventType;
  /** 유형을 골랐을 때만 있다 */
  category?: string;
  /** 비어 있으면 검색창만 연 것이고, 없으면 홈이다 */
  keyword?: string;
  sort: EventSort;
  page: number;
};

/** 주소 뒤에 붙은 값에서 읽는다. 모르는 값은 고르지 않은 것으로 본다 */
export function eventListFilterOf(values: Record<string, string | string[] | undefined>): EventListFilter {
  const type = keyOf(EVENT_TYPES, singleValue(values.type));
  const page = Number(singleValue(values.page));
  return {
    type,
    category: type && singleValue(values.category),
    keyword: singleValue(values.keyword),
    sort: keyOf(EVENT_SORTS, singleValue(values.sort)) ?? "SESSION_DATE",
    page: Number.isSafeInteger(page) && page > 1 ? page : 1,
  };
}

/** 고른 것 가운데 일부를 바꾼 목록의 주소. 쪽을 따로 적지 않으면 첫 쪽으로 간다 */
export function eventListHref(filter: EventListFilter, changes: Partial<EventListFilter>): string {
  const { type, category, keyword, sort, page } = { ...filter, page: 1, ...changes };
  const params = new URLSearchParams();
  if (keyword !== undefined) params.set("keyword", keyword);
  if (type) params.set("type", type);
  if (type && category) params.set("category", category);
  if (sort !== "SESSION_DATE") params.set("sort", sort);
  if (page > 1) params.set("page", String(page));
  return params.size > 0 ? `/?${params}` : "/";
}

function keyOf<Key extends string>(names: Record<Key, string>, value: string | undefined): Key | undefined {
  return value !== undefined && Object.hasOwn(names, value) ? (value as Key) : undefined;
}
