const ZONE_COLOR_COUNT = 8;

/** 구역에 고를 수 있는 색. 디자인 토큰의 구역 색을 서버가 받는 #RRGGBB로 읽는다 */
export function zoneColors(): string[] {
  const styles = getComputedStyle(document.documentElement);
  return Array.from({ length: ZONE_COLOR_COUNT }, (_, index) => styles.getPropertyValue(`--color-zone-${index + 1}`).trim().toUpperCase());
}

/** 아직 쓰지 않은 색부터 */
export function nextZoneColor(colors: readonly string[], used: readonly string[]): string {
  return colors.find((color) => !used.includes(color)) ?? colors[0];
}
