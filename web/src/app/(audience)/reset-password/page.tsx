import type { Metadata } from "next";
import { Suspense } from "react";
import { ResetPasswordForm } from "@/features/account/ResetPasswordForm";
import { NarrowPage } from "@/shared/layout/NarrowPage";
import { singleValue } from "@/shared/navigation/searchParams";

export const metadata: Metadata = { title: "비밀번호 재설정" };

export default function ResetPasswordPage({ searchParams }: PageProps<"/reset-password">) {
  return (
    <NarrowPage title="비밀번호 재설정" backHref="/login">
      <Suspense>
        {searchParams.then((values) => (
          <ResetPasswordForm
            kind="audience"
            token={singleValue(values.token) ?? ""}
            returnPath={singleValue(values.returnPath)}
          />
        ))}
      </Suspense>
    </NarrowPage>
  );
}
