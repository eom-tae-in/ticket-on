"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import { useState, type ReactNode } from "react";
import { ListPage, ListSection } from "@/shared/layout/ListPage";
import { QueryView } from "@/shared/layout/QueryView";
import { formatDigits, PHONE_NUMBER_FORMAT } from "@/shared/lib/digits";
import { textOf } from "@/shared/lib/fieldValues";
import { useAction } from "@/shared/lib/useAction";
import { leaveTo } from "@/shared/navigation/leaveTo";
import { MY_ACCOUNT_HREF, MY_HREF } from "@/shared/navigation/myPages";
import { Button } from "@/shared/ui/Button";
import { Dialog } from "@/shared/ui/Dialog";
import { FormDialog } from "@/shared/ui/FormDialog";
import { ButtonRow, ListRow } from "@/shared/ui/ListRow";
import { useToast } from "@/shared/ui/Toast";
import { getOAuthProviders, requestPasswordReset, type OAuthProvider } from "./accountApi";
import { OAUTH_LINK_RETURN_PATH, PROVIDER_NAMES } from "./accountPages";
import { PhoneNumberField } from "./DigitsFields";
import { changePhoneNumber, getMyAccount, MY_ACCOUNT_KEY, startOAuthLink, unlinkOAuth } from "./myAccountApi";
import { OAuthFailure } from "./OAuthFailure";

type OpenDialog = "phoneNumber" | "password" | OAuthProvider;

/** 계정 정보 — 휴대폰 번호와 비밀번호를 바꾸고 카카오·구글을 연결하거나 해제한다 */
export function MyAccountScreen({ linkFailed }: { linkFailed: boolean }) {
  const queryClient = useQueryClient();
  const showToast = useToast();
  const [dialog, setDialog] = useState<OpenDialog>();
  const account = useQuery({ queryKey: MY_ACCOUNT_KEY, queryFn: getMyAccount });
  // 못 받아 오면 이미 연결한 것만 보인다
  const available = useQuery({ queryKey: ["oauth-providers"], queryFn: getOAuthProviders });
  const close = () => setDialog(undefined);

  const { run: act, pending } = useAction(async (action: () => Promise<string>) => {
    showToast(await action(), "success");
    close();
    await queryClient.invalidateQueries({ queryKey: MY_ACCOUNT_KEY });
  });
  const { run: link, pending: linking } = useAction(async (provider: OAuthProvider) =>
    leaveTo(await startOAuthLink(provider, OAUTH_LINK_RETURN_PATH)),
  );

  return (
    <ListPage title="계정 정보" backHref={MY_HREF}>
      {linkFailed && (
        <div className="px-md pt-md empty:hidden">
          <OAuthFailure />
        </div>
      )}
      <QueryView query={account}>
        {({ name, birthDate, email, phoneNumber, linkedOAuthProviders }) => {
          const providers = (Object.keys(PROVIDER_NAMES) as OAuthProvider[]).filter(
            (provider) => linkedOAuthProviders.includes(provider) || available.data?.includes(provider),
          );
          const unlinking = linkedOAuthProviders.find((provider) => provider === dialog);
          return (
            <>
              <ListSection title="기본 정보">
                <ListRow title="이름" caption={name} />
                <ListRow title="생년월일" caption={birthDate.split("-").map(Number).join(". ")} />
                <ListRow title="이메일" caption={email} />
                <ButtonRow title="휴대폰" caption={formatDigits(phoneNumber, PHONE_NUMBER_FORMAT)} onClick={() => setDialog("phoneNumber")} />
              </ListSection>
              <ListSection title="로그인">
                <ButtonRow title="비밀번호 바꾸기" onClick={() => setDialog("password")} />
                {providers.map((provider) => {
                  const linked = linkedOAuthProviders.includes(provider);
                  return (
                    <ButtonRow
                      key={provider}
                      title={PROVIDER_NAMES[provider]}
                      caption={linked ? "연결됨" : "연결 안 됨"}
                      pending={linking}
                      onClick={() => (linked ? setDialog(provider) : link(provider))}
                    />
                  );
                })}
              </ListSection>
              {dialog === "phoneNumber" && (
                <FormDialog
                  title="휴대폰 번호 바꾸기"
                  submitLabel="바꾸기"
                  fieldOfCode={{ PHONE_NUMBER_ALREADY_REGISTERED: "phoneNumber" }}
                  onSubmit={async (values) => {
                    await changePhoneNumber(textOf(values, "phoneNumber"));
                    await queryClient.invalidateQueries({ queryKey: MY_ACCOUNT_KEY });
                    showToast("휴대폰 번호를 바꿨습니다", "success");
                  }}
                  onClose={close}
                >
                  {(errors) => <PhoneNumberField helper="공연 안내 문자를 이 번호로 보냅니다." error={errors.phoneNumber} />}
                </FormDialog>
              )}
              <ConfirmDialog
                open={dialog === "password"}
                title="비밀번호를 바꿀까요?"
                confirmLabel="메일 받기"
                pending={pending}
                onConfirm={() =>
                  act(async () => {
                    await requestPasswordReset("audience", { email, returnPath: MY_ACCOUNT_HREF });
                    return "비밀번호를 바꿀 링크를 보냈습니다";
                  })
                }
                onClose={close}
              >
                {email}로 새 비밀번호를 정하는 링크를 보냅니다. 링크는 1시간 동안 열립니다.
              </ConfirmDialog>
              <ConfirmDialog
                open={unlinking !== undefined}
                title={`${unlinking && PROVIDER_NAMES[unlinking]} 연결을 해제할까요?`}
                confirmLabel="연결 해제"
                pending={pending}
                onConfirm={() =>
                  unlinking &&
                  act(async () => {
                    await unlinkOAuth(unlinking);
                    return `${PROVIDER_NAMES[unlinking]} 연결을 해제했습니다`;
                  })
                }
                onClose={close}
              >
                해제하면 이 계정에 {unlinking && PROVIDER_NAMES[unlinking]}로 로그인할 수 없습니다. 언제든 다시 연결할 수 있습니다.
              </ConfirmDialog>
            </>
          );
        }}
      </QueryView>
    </ListPage>
  );
}

type ConfirmDialogProps = {
  open: boolean;
  title: string;
  confirmLabel: string;
  pending: boolean;
  onConfirm: () => void;
  onClose: () => void;
  children: ReactNode;
};

function ConfirmDialog({ open, title, confirmLabel, pending, onConfirm, onClose, children }: ConfirmDialogProps) {
  return (
    <Dialog
      open={open}
      title={title}
      onClose={onClose}
      actions={
        <>
          <Button variant="secondary" size="medium" onClick={onClose}>
            취소
          </Button>
          <Button size="medium" pending={pending} onClick={onConfirm}>
            {confirmLabel}
          </Button>
        </>
      }
    >
      {children}
    </Dialog>
  );
}
