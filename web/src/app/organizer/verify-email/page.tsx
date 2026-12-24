import type { Metadata } from "next";
import { Suspense } from "react";
import { VerifyEmail } from "@/features/account/VerifyEmail";
import { NarrowPage } from "@/shared/layout/NarrowPage";
import { singleValue } from "@/shared/navigation/searchParams";

export const metadata: Metadata = { title: "주최자 이메일 인증" };

export default function OrganizerVerifyEmailPage({ searchParams }: PageProps<"/organizer/verify-email">) {
  return (
    <NarrowPage title="주최자 회원가입" backHref="/organizer/login">
      <Suspense>
        {searchParams.then((values) => (
          <VerifyEmail
            kind="staff"
            token={singleValue(values.token) ?? ""}
            returnPath={singleValue(values.returnPath)}
          />
        ))}
      </Suspense>
    </NarrowPage>
  );
}
