"use client";

import { useEffect, useEffectEvent, useRef, type ReactNode } from "react";

type FormProps = {
  /** 폼 밖에 있는 보내기 버튼이 form으로 가리킬 이름 */
  id?: string;
  onSubmit: (values: FormData) => void;
  /** 칸별 오류. 새로 생기면 첫 오류 칸으로 초점을 옮긴다 */
  fieldErrors?: Readonly<Record<string, string>>;
  /** 칸이 바뀔 때마다, 그리고 화면이 준비된 순간 지금 값으로 부른다. 다 채웠는지 볼 때 쓴다 */
  onValuesChange?: (values: FormData) => void;
  children: ReactNode;
  className?: string;
};

/**
 * 입력 칸이 있는 화면의 틀. 입력 검사는 서버가 하고 그 문구를 칸 아래에 보이므로 브라우저의 검사 말풍선은 끈다.
 *
 * method가 post인 것은 화면이 다 준비되기 전에 눌렀을 때 비밀번호가 주소에 남지 않게 하려는 것이다.
 */
export function Form({ id, onSubmit, fieldErrors = {}, onValuesChange, children, className }: FormProps) {
  const ref = useRef<HTMLFormElement>(null);
  const errorKey = JSON.stringify(fieldErrors);

  useEffect(() => {
    if (errorKey !== "{}") {
      ref.current?.querySelector<HTMLElement>("[aria-invalid=true]")?.focus();
    }
  }, [errorKey]);

  // 화면이 준비되기 전에 적었거나 브라우저가 채워 둔 값도 놓치지 않는다
  const reportInitialValues = useEffectEvent(() => ref.current && onValuesChange?.(new FormData(ref.current)));
  useEffect(() => {
    reportInitialValues();
  }, []);

  return (
    <form
      ref={ref}
      id={id}
      noValidate
      method="post"
      className={className}
      onInput={(event) => onValuesChange?.(new FormData(event.currentTarget))}
      onSubmit={(event) => {
        event.preventDefault();
        onSubmit(new FormData(event.currentTarget));
      }}
    >
      {children}
    </form>
  );
}
