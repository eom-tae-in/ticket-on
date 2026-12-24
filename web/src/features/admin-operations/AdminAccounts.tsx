"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { QueryView } from "@/shared/layout/QueryView";
import { formatPastDate } from "@/shared/lib/koreanTime";
import { textOf } from "@/shared/lib/fieldValues";
import { Badge } from "@/shared/ui/Badge";
import { Button } from "@/shared/ui/Button";
import { FormDialog } from "@/shared/ui/FormDialog";
import { PageHeader } from "@/shared/ui/PageHeader";
import { RadioField } from "@/shared/ui/RadioField";
import { RadioGroup } from "@/shared/ui/RadioGroup";
import { Table, TableCell, TableRow } from "@/shared/ui/Table";
import { TextField } from "@/shared/ui/TextField";
import { useToast } from "@/shared/ui/Toast";
import { ADMIN_ACCOUNTS_KEY, getAdminAccounts, issueAdminAccount, type AdminAccount } from "./operationsApi";

const COLUMNS = [{ label: "이메일" }, { label: "등급", width: "w-[160px]" }, { label: "만든 날", width: "w-[160px]" }];

/** 관리자 계정 — 최고 관리자가 다른 관리자의 계정을 만든다 (docs/01 "관리자 2등급") */
export function AdminAccounts() {
  const [creating, setCreating] = useState(false);
  const accounts = useQuery({ queryKey: ADMIN_ACCOUNTS_KEY, queryFn: getAdminAccounts });
  return (
    <QueryView query={accounts}>
      {(list) => (
        <>
          <PageHeader
            title="관리자 계정"
            description={`최고 관리자 ${countOf(list, "SUPER_ADMIN")}명 · 관리자 ${countOf(list, "ADMIN")}명`}
            actions={
              <Button size="medium" onClick={() => setCreating(true)}>
                관리자 계정 만들기
              </Button>
            }
          />
          <Table label="관리자 계정" columns={COLUMNS}>
            {list.map(({ adminAccountId, email, grade, issuedAt }) => (
              <TableRow key={adminAccountId}>
                <TableCell primary>{email}</TableCell>
                <TableCell>{grade === "SUPER_ADMIN" ? <Badge tone="brand">최고 관리자</Badge> : <Badge>관리자</Badge>}</TableCell>
                <TableCell>{formatPastDate(issuedAt)}</TableCell>
              </TableRow>
            ))}
          </Table>
          {creating && <CreateDialog onClose={() => setCreating(false)} />}
        </>
      )}
    </QueryView>
  );
}

function CreateDialog({ onClose }: { onClose: () => void }) {
  const queryClient = useQueryClient();
  const showToast = useToast();
  return (
    <FormDialog
      title="관리자 계정 만들기"
      submitLabel="만들기"
      cancelLabel="닫기"
      onClose={onClose}
      onSubmit={async (values) => {
        const email = textOf(values, "email");
        await issueAdminAccount({
          email,
          password: textOf(values, "password"),
          grade: textOf(values, "grade") === "SUPER_ADMIN" ? "SUPER_ADMIN" : "ADMIN",
        });
        await queryClient.invalidateQueries({ queryKey: ADMIN_ACCOUNTS_KEY });
        showToast(`${email} 계정을 만들었습니다`, "success");
      }}
      fieldOfCode={{ ADMIN_EMAIL_ALREADY_REGISTERED: "email" }}
    >
      {(fieldErrors) => (
        <>
          <TextField size="medium" type="email" name="email" label="이메일" autoComplete="off" error={fieldErrors.email} />
          <TextField
            size="medium"
            type="password"
            name="password"
            label="비밀번호"
            helper="받을 사람에게 직접 전해 주세요"
            autoComplete="new-password"
            error={fieldErrors.password}
          />
          <RadioGroup label="등급" stacked>
            <RadioField name="grade" value="ADMIN" label="관리자" defaultChecked />
            <RadioField
              name="grade"
              value="SUPER_ADMIN"
              label="최고 관리자"
              description="영구 정지와 관리자 계정 발급까지 할 수 있습니다"
            />
          </RadioGroup>
        </>
      )}
    </FormDialog>
  );
}

function countOf(accounts: readonly AdminAccount[], grade: AdminAccount["grade"]): number {
  return accounts.filter((account) => account.grade === grade).length;
}
