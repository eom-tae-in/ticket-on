import type { Metadata } from "next";
import { Suspense } from "react";
import { LoginForm } from "@/features/account/LoginForm";
import { NarrowPage } from "@/shared/layout/NarrowPage";
import { singleValue } from "@/shared/navigation/searchParams";

export const metadata: Metadata = { title: "관리자 로그인" };

export default function AdminLoginPage({ searchParams }: PageProps<"/admin/login">) {
  return (
    <NarrowPage title="관리자 로그인" backHref="/">
      <Suspense>
        {searchParams.then((values) => (
          <LoginForm kind="admin" returnPath={singleValue(values.returnPath)} />
        ))}
      </Suspense>
    </NarrowPage>
  );
}
