/** 한 번에 고를 수 있는 좌석이 이보다 많으면 알린다(docs/06 "1회 선택 매수") */
const WARNING_SEATS = 8;
const WARNING_RATIO = 0.1;

/** 한 번에 고를 수 있는 좌석이 전체의 얼마인지. 배치도를 아직 만들지 않았으면 알 수 없다 */
export function describeSeatLimit(limit: number, totalSeats: number): { text?: string; warning: boolean } {
  if (!Number.isInteger(limit) || limit < 1) {
    return { warning: false };
  }
  if (totalSeats === 0) {
    return { warning: limit > WARNING_SEATS };
  }
  const ratio = limit / totalSeats;
  return {
    text: `전체 ${totalSeats}석의 ${ratio < 0.01 ? "1% 미만" : `${Math.round(ratio * 100)}%`}입니다`,
    warning: limit > WARNING_SEATS || ratio > WARNING_RATIO,
  };
}
