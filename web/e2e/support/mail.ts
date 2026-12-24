import { expect } from "@playwright/test";
import { readFile } from "node:fs/promises";
import { API_LOG_FILE } from "./environment";

/** 그 주소로 간 마지막 메일에서 이 화면을 여는 링크를 찾는다. 메일이 갈 때까지 기다린다 */
export async function linkInLastMail(recipient: string, page: string): Promise<string> {
  let link: string | undefined;
  await expect
    .poll(async () => (link = findLink(await readFile(API_LOG_FILE, "utf8"), recipient, page)), {
      message: `${recipient}에게 간 메일의 ${page} 링크`,
    })
    .toBeTruthy();
  return link!;
}

function findLink(log: string, recipient: string, page: string): string | undefined {
  const mail = log.split("[기록만] ").findLast((record) => record.startsWith(`이메일 — 받는 곳: ${recipient},`));
  return mail?.match(/https?:\/\/\S+/g)?.find((link) => new URL(link).pathname === page);
}
