/** 숫자를 묶음마다 끊어 보이는 모양 — 전화번호 [3, 4, 4]와 "-" → 010-1234-5678 */
export type DigitFormat = { groups: readonly number[]; separator: string };

export const PHONE_NUMBER_FORMAT: DigitFormat = { groups: [3, 4, 4], separator: "-" };
export const DATE_FORMAT: DigitFormat = { groups: [4, 2, 2], separator: ". " };

export function digitsOf(text: string): string {
  return text.replace(/\D/g, "");
}

/** 숫자만 골라 모양대로 끊는다. 모양보다 긴 숫자는 버린다 */
export function formatDigits(text: string, { groups, separator }: DigitFormat): string {
  const digits = digitsOf(text);
  const parts: string[] = [];
  let start = 0;
  for (const length of groups) {
    if (start >= digits.length) {
      break;
    }
    parts.push(digits.slice(start, start + length));
    start += length;
  }
  return parts.join(separator);
}

/**
 * 입력 칸의 값을 모양대로 고치고, 커서를 적던 숫자 바로 뒤에 둔다. 가운데를 고칠 때 커서가 맨 뒤로 튀지 않는다.
 */
export function formatDigitsInput(input: HTMLInputElement, format: DigitFormat): void {
  const caret = input.selectionStart ?? input.value.length;
  const digitsBeforeCaret = digitsOf(input.value.slice(0, caret)).length;
  input.value = formatDigits(input.value, format);
  let position = 0;
  for (let count = 0; count < digitsBeforeCaret && position < input.value.length; position++) {
    if (/\d/.test(input.value[position])) {
      count++;
    }
  }
  input.setSelectionRange(position, position);
}

/** "1996. 05. 09" → "1996-05-09" */
export function toIsoDate(text: string): string {
  return formatDigits(text, { ...DATE_FORMAT, separator: "-" });
}
