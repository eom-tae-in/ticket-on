"use client";

import { LoaderCircle } from "lucide-react";
import { useRouter } from "next/navigation";
import { useEffect } from "react";
import { leaveTo } from "@/shared/navigation/leaveTo";
import { getOAuthResult } from "./accountApi";
import { OAUTH_LINK_FAILED_PAGE, OAUTH_LINK_RETURN_PATH } from "./accountPages";

const FAILED_LOGIN_PAGE = "/login?oauthFailed";

/** 카카오·구글에서 돌아온 곳. 결과를 보고 바로 다음 화면으로 넘긴다 */
export function OAuthResult() {
  const router = useRouter();

  useEffect(() => {
    getOAuthResult().then(
      (result) => {
        switch (result.outcome) {
          case "LOGGED_IN":
          case "LINKED":
            return leaveTo(result.returnPath);
          case "SIGNUP_REQUIRED":
            return router.replace("/signup/additional");
          case "FAILED":
            return router.replace(
              result.returnPath === OAUTH_LINK_RETURN_PATH
                ? OAUTH_LINK_FAILED_PAGE
                : `${FAILED_LOGIN_PAGE}&returnPath=${encodeURIComponent(result.returnPath)}`,
            );
        }
      },
      () => router.replace(FAILED_LOGIN_PAGE),
    );
  }, [router]);

  return (
    <p role="status" className="m-auto flex items-center gap-xs text-body-medium text-text-secondary">
      <LoaderCircle aria-hidden className="size-icon-md animate-spin motion-reduce:animate-none" />
      로그인하고 있습니다
    </p>
  );
}
