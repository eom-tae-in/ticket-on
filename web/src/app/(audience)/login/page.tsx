import type { Metadata } from "next";
import { Suspense } from "react";
import { LoginForm } from "@/features/account/LoginForm";
import { NarrowPage } from "@/shared/layout/NarrowPage";
import { singleValue } from "@/shared/navigation/searchParams";

export const metadata: Metadata = { title: "로그인" };

export default function LoginPage({ searchParams }: PageProps<"/login">) {
  return (
    <NarrowPage backHref="/">
      <Suspense>
        {searchParams.then((values) => (
          <LoginForm kind="audience" returnPath={singleValue(values.returnPath)} oauthFailed={"oauthFailed" in values} />
        ))}
      </Suspense>
    </NarrowPage>
  );
}
