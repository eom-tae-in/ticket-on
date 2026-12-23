/** 입력 칸의 글자. 칸이 없으면 빈 글자 */
export function textOf(values: FormData, name: string): string {
  const value = values.get(name);
  return typeof value === "string" ? value : "";
}

export function areAllFilled(values: FormData, names: readonly string[]): boolean {
  return names.every((name) => textOf(values, name).trim() !== "");
}
