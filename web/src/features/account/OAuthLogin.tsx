"use client";

import { useEffect, useState } from "react";
import { getOAuthProviders, oauthStartPath, type OAuthProvider } from "./accountApi";
import { OAuthButton } from "./OAuthButton";

/**
 * 카카오·구글로 계속하기. 서버에 키가 있는 제공자만 보인다. 못 받아 오면 보이지 않고, 이메일 로그인은 그대로 된다.
 */
export function OAuthLogin({ returnPath }: { returnPath?: string }) {
  const [providers, setProviders] = useState<OAuthProvider[]>([]);

  useEffect(() => {
    getOAuthProviders().then(setProviders, () => {});
  }, []);

  if (providers.length === 0) {
    return null;
  }
  return (
    <div className="flex flex-col gap-md">
      <div className="flex items-center gap-sm text-caption text-text-tertiary">
        <hr className="flex-1 border-border-default" />
        또는
        <hr className="flex-1 border-border-default" />
      </div>
      {providers.map((provider) => (
        <OAuthButton key={provider} provider={provider} href={oauthStartPath(provider, returnPath)} />
      ))}
    </div>
  );
}
