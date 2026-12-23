/** 주소 뒤에 붙은 값 하나. 같은 이름이 여럿이면 첫 값이다 */
export function singleValue(value: string | string[] | undefined): string | undefined {
  return Array.isArray(value) ? value[0] : value;
}
