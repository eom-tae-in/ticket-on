import type { Metadata } from "next";
import { Suspense } from "react";
import { ResetPasswordForm } from "@/features/account/ResetPasswordForm";
import { NarrowPage } from "@/shared/layout/NarrowPage";
import { singleValue } from "@/shared/navigation/searchParams";

export const metadata: Metadata = { title: "주최자 비밀번호 재설정" };

export default function OrganizerResetPasswordPage({ searchParams }: PageProps<"/organizer/reset-password">) {
  return (
    <NarrowPage title="주최자 비밀번호 재설정" backHref="/organizer/login">
      <Suspense>
        {searchParams.then((values) => (
          <ResetPasswordForm
            kind="staff"
            token={singleValue(values.token) ?? ""}
            returnPath={singleValue(values.returnPath)}
          />
        ))}
      </Suspense>
    </NarrowPage>
  );
}
