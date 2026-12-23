import type { Metadata } from "next";
import { Suspense } from "react";
import { LoginForm } from "@/features/account/LoginForm";
import { NarrowPage } from "@/shared/layout/NarrowPage";
import { singleValue } from "@/shared/navigation/searchParams";

export const metadata: Metadata = { title: "주최자 로그인" };

export default function OrganizerLoginPage({ searchParams }: PageProps<"/organizer/login">) {
  return (
    <NarrowPage title="주최자 로그인" backHref="/">
      <Suspense>
        {searchParams.then((values) => (
          <LoginForm kind="staff" returnPath={singleValue(values.returnPath)} />
        ))}
      </Suspense>
    </NarrowPage>
  );
}
