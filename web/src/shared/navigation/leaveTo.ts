/**
 * 화면을 새로 열며 옮긴다. 로그인이 바뀐 뒤처럼 앞 화면의 값이 남으면 안 될 때 쓴다. 뒤로 가기로 지금 화면에 돌아오지 않는다.
 *
 * 옮기는 동안 버튼이 다시 눌리지 않게 끝나지 않는 약속을 돌려준다.
 */
export function leaveTo(path: string): Promise<never> {
  window.location.replace(path);
  return new Promise(() => {});
}
