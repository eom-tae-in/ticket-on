"use client";

import { useEffect, useRef, useState } from "react";
import { TopAppBar } from "@/shared/ui/TopAppBar";
import { ShareButton } from "./ShareButton";

/** 포스터 위의 투명한 앱 바. 포스터를 지나 스크롤하면 제목이 있는 앱 바로 바뀐다. 포스터의 바로 앞에 둔다 */
export function EventTopBar({ title, shareable }: { title: string; shareable: boolean }) {
  const posterEnd = useRef<HTMLSpanElement>(null);
  const [pastPoster, setPastPoster] = useState(false);

  useEffect(() => {
    const observer = new IntersectionObserver(([entry]) => setPastPoster(!entry.isIntersecting && entry.boundingClientRect.top <= 0));
    observer.observe(posterEnd.current!);
    return () => observer.disconnect();
  }, []);

  return (
    <>
      <div className="fixed top-0 z-10 w-full max-w-[480px]">
        <TopAppBar
          variant={pastPoster ? "surface" : "transparent"}
          title={pastPoster ? title : undefined}
          titleRepeated
          backHref="/"
          actions={shareable && <ShareButton title={title} />}
        />
      </div>
      {/* 포스터(3:4)의 끝에서 앱 바 높이만큼 위 */}
      <span ref={posterEnd} aria-hidden className="pointer-events-none absolute top-0 -mt-[56px] aspect-[3/4] w-full" />
    </>
  );
}
