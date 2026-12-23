/** instagram.com/…처럼 앞을 빼고 적은 주소에 https://를 붙인다 */
export function withScheme(link: string): string {
  return /^https?:\/\//i.test(link) ? link : `https://${link}`;
}
