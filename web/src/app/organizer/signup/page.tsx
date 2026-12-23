import type { Metadata } from "next";
import { Suspense } from "react";
import { StaffSignUpForm } from "@/features/account/StaffSignUpForm";
import { NarrowPage } from "@/shared/layout/NarrowPage";
import { singleValue } from "@/shared/navigation/searchParams";

export const metadata: Metadata = { title: "주최자 회원가입" };

export default function OrganizerSignUpPage({ searchParams }: PageProps<"/organizer/signup">) {
  return (
    <NarrowPage title="주최자 회원가입" backHref="/organizer/login">
      <Suspense>
        {searchParams.then((values) => (
          <StaffSignUpForm returnPath={singleValue(values.returnPath)} />
        ))}
      </Suspense>
    </NarrowPage>
  );
}
