import { useEffect } from "react";

/** 줄이 끊긴 사이에 화면이 꺼지지 않게 한다. 브라우저가 막으면(배터리 절약 등) 그대로 둔다 */
export function useKeepAwake(): void {
  useEffect(() => {
    let lock: WakeLockSentinel | undefined;
    let left = false;

    // 다른 앱에 다녀오면 풀리므로 돌아올 때마다 다시 건다
    async function keep() {
      if (document.visibilityState !== "visible" || !("wakeLock" in navigator)) {
        return;
      }
      try {
        lock = await navigator.wakeLock.request("screen");
        if (left) {
          await lock.release();
        }
      } catch {
        // 화면이 평소처럼 꺼질 뿐이다
      }
    }

    void keep();
    document.addEventListener("visibilitychange", keep);
    return () => {
      left = true;
      document.removeEventListener("visibilitychange", keep);
      void lock?.release();
    };
  }, []);
}
