import { ChevronLeft, ChevronRight } from "lucide-react";
import { ButtonLink } from "@/shared/ui/Button";

type PageLinksProps = {
  page: number;
  lastPage: number;
  hrefOf: (page: number) => string;
};

/** 쪽 넘기기. 한 쪽뿐이면 보이지 않는다 */
export function PageLinks({ page, lastPage, hrefOf }: PageLinksProps) {
  if (lastPage <= 1) {
    return null;
  }
  return (
    <nav aria-label="쪽 넘기기" className="grid grid-cols-3 items-center px-lg pt-xl">
      <span className="justify-self-start">
        {page > 1 && (
          <ButtonLink href={hrefOf(page - 1)} variant="tertiary" size="medium" leadingIcon={<ChevronLeft aria-hidden className="size-icon-md" />}>
            이전
          </ButtonLink>
        )}
      </span>
      <span className="justify-self-center text-body-medium text-text-secondary">
        <span className="sr-only">지금 쪽 </span>
        {page} / {lastPage}
      </span>
      <span className="justify-self-end">
        {page < lastPage && (
          <ButtonLink href={hrefOf(page + 1)} variant="tertiary" size="medium" trailingIcon={<ChevronRight aria-hidden className="size-icon-md" />}>
            다음
          </ButtonLink>
        )}
      </span>
    </nav>
  );
}
