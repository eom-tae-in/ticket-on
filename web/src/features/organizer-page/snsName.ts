import { withScheme } from "@/shared/lib/links";

const SERVICES: [domain: string, name: string][] = [
  ["instagram.com", "인스타그램"],
  ["youtube.com", "유튜브"],
  ["youtu.be", "유튜브"],
  ["facebook.com", "페이스북"],
  ["x.com", "X"],
  ["twitter.com", "X"],
  ["blog.naver.com", "네이버 블로그"],
  ["tiktok.com", "틱톡"],
];

/** 링크에 보일 이름. 아는 서비스가 아니면 사이트 주소를 보인다 */
export function snsName(link: string): string {
  const host = URL.parse(withScheme(link))?.hostname.replace(/^(www|m)\./, "") ?? link;
  return SERVICES.find(([domain]) => host === domain || host.endsWith(`.${domain}`))?.[1] ?? host;
}
