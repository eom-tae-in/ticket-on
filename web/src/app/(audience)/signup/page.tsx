import type { Metadata } from "next";
import { Suspense } from "react";
import { AudienceSignUpForm } from "@/features/account/AudienceSignUpForm";
import { NarrowPage } from "@/shared/layout/NarrowPage";
import { singleValue } from "@/shared/navigation/searchParams";

export const metadata: Metadata = { title: "회원가입" };

export default function SignUpPage({ searchParams }: PageProps<"/signup">) {
  return (
    <NarrowPage title="회원가입" backHref="/login">
      <Suspense>
        {searchParams.then((values) => (
          <AudienceSignUpForm returnPath={singleValue(values.returnPath)} />
        ))}
      </Suspense>
    </NarrowPage>
  );
}
