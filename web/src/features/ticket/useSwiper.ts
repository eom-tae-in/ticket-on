"use client";

import { useEffect, useRef, useState, type UIEvent } from "react";

/** 옆으로 밀어 한 장씩 보는 목록. 목록에 listProps를 넘기고, 한 장은 목록의 너비를 꽉 채운다 */
export function useSwiper(firstIndex: number) {
  const ref = useRef<HTMLUListElement>(null);
  const [index, setIndex] = useState(firstIndex);

  // 처음 열 때만 그 장으로 옮긴다. 그 뒤에는 손으로 민 자리를 따른다
  const openedAt = useRef(firstIndex);
  useEffect(() => {
    const list = ref.current;
    if (list) {
      list.scrollLeft = openedAt.current * list.clientWidth;
    }
  }, []);

  return {
    listProps: {
      ref,
      onScroll: ({ currentTarget: list }: UIEvent<HTMLUListElement>) => setIndex(Math.round(list.scrollLeft / Math.max(1, list.clientWidth))),
    },
    index,
    moveTo(next: number) {
      ref.current?.scrollTo({ left: next * ref.current.clientWidth, behavior: "smooth" });
    },
  };
}
