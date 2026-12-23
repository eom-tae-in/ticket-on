/** 클래스 이름을 잇는다. 조건에 맞지 않는 것(false, undefined)은 뺀다 */
export function classNames(...names: (string | false | undefined)[]): string {
  return names.filter(Boolean).join(" ");
}
