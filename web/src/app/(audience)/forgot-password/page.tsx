import type { Metadata } from "next";
import { Suspense } from "react";
import { ForgotPasswordForm } from "@/features/account/ForgotPasswordForm";
import { NarrowPage } from "@/shared/layout/NarrowPage";
import { singleValue } from "@/shared/navigation/searchParams";

export const metadata: Metadata = { title: "비밀번호 찾기" };

export default function ForgotPasswordPage({ searchParams }: PageProps<"/forgot-password">) {
  return (
    <NarrowPage title="비밀번호 찾기" backHref="/login">
      <Suspense>
        {searchParams.then((values) => (
          <ForgotPasswordForm
            initialKind={singleValue(values.account) === "staff" ? "staff" : "audience"}
            returnPath={singleValue(values.returnPath)}
          />
        ))}
      </Suspense>
    </NarrowPage>
  );
}
