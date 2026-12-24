"use client";

import { useState } from "react";
import { Button } from "@/shared/ui/Button";
import { TextField } from "@/shared/ui/TextField";

type SearchFormProps = {
  /** 무엇으로 찾는지 — 이메일, 이름 */
  label: string;
  /** 비운 채로도 찾을 수 있는지 — 목록을 처음으로 되돌린다 */
  clearable?: boolean;
  pending?: boolean;
  error?: string;
  onSearch: (keyword: string) => void;
};

/** 찾기 칸. 개인정보가 들어가는 말이라 주소에 남기지 않는다 */
export function SearchForm({ label, clearable = false, pending, error, onSearch }: SearchFormProps) {
  const [keyword, setKeyword] = useState("");
  return (
    <form
      role="search"
      className="max-w-[480px]"
      onSubmit={(event) => {
        event.preventDefault();
        if (clearable || keyword.trim() !== "") {
          onSearch(keyword.trim());
        }
      }}
    >
      <TextField
        size="medium"
        label={label}
        autoComplete="off"
        value={keyword}
        onChange={(event) => setKeyword(event.target.value)}
        error={error}
        beside={
          <Button type="submit" variant="secondary" size="medium" pending={pending}>
            찾기
          </Button>
        }
      />
    </form>
  );
}
