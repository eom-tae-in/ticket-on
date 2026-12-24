/** 같은 QR이 이만큼 보이지 않다가 다시 보이면 새로 찍은 것이다 */
const GONE_MILLISECONDS = 2000;

/**
 * 카메라는 앞에 있는 QR을 1초에 몇 번씩 읽는다. 한 번 찍은 QR은 카메라에서 치울 때까지 다시 찍지 않는다. 그러지 않으면 통과한 표가 곧바로 "이미 입장한
 * 티켓"으로 바뀐다.
 */
export function createReadFilter(now: () => number = Date.now) {
  let lastText: string | undefined;
  let lastSeenAt = 0;

  return {
    /** 새로 찍은 QR인지. 볼 때마다 부른다 */
    isNew(text: string): boolean {
      const seenAt = now();
      const repeated = text === lastText && seenAt - lastSeenAt < GONE_MILLISECONDS;
      lastText = text;
      lastSeenAt = seenAt;
      return !repeated;
    },
    /** 보내지 못했으니 같은 QR도 바로 다시 찍게 한다 */
    forget(): void {
      lastText = undefined;
    },
  };
}
