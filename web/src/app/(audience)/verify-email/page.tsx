import type { Metadata } from "next";
import { Suspense } from "react";
import { VerifyEmail } from "@/features/account/VerifyEmail";
import { NarrowPage } from "@/shared/layout/NarrowPage";
import { singleValue } from "@/shared/navigation/searchParams";

export const metadata: Metadata = { title: "이메일 인증" };

export default function VerifyEmailPage({ searchParams }: PageProps<"/verify-email">) {
  return (
    <NarrowPage title="회원가입" backHref="/login">
      <Suspense>
        {searchParams.then((values) => (
          <VerifyEmail
            kind="audience"
            token={singleValue(values.token) ?? ""}
            returnPath={singleValue(values.returnPath)}
          />
        ))}
      </Suspense>
    </NarrowPage>
  );
}
