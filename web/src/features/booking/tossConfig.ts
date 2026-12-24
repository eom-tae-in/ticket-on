/** 결제창을 여는 데 필요한 값. 클라이언트 키는 브라우저에 보여도 되는 값이다 */
export type TossConfig = {
  clientKey: string;
  /** 가짜 결제 서버(tools/fake-toss)로 볼 때만 넣는 SDK 주소 */
  sdkUrl?: string;
};

/** 화면 서버의 환경 변수에서 읽는다. 요청이 올 때 읽으므로 키가 바뀌어도 다시 빌드하지 않는다 */
export function tossConfig(): TossConfig {
  return { clientKey: process.env.TOSS_CLIENT_KEY ?? "", sdkUrl: process.env.TOSS_SDK_URL || undefined };
}
