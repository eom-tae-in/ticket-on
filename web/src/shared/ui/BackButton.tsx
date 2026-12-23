"use client";

import { ArrowLeft } from "lucide-react";
import { useRouter } from "next/navigation";
import { IconButton } from "./IconButton";

/** 앞 화면으로. 링크로 바로 들어와 앞 화면이 없으면 fallbackHref로 간다 */
export function BackButton({ fallbackHref }: { fallbackHref: string }) {
  const router = useRouter();

  return (
    <IconButton
      label="뒤로"
      icon={<ArrowLeft aria-hidden className="size-icon-lg" />}
      onClick={() => (window.history.length > 1 ? router.back() : router.replace(fallbackHref))}
    />
  );
}
