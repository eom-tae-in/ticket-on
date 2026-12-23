"use client";

import { ChevronDown } from "lucide-react";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { BottomSheet } from "@/shared/ui/BottomSheet";
import { Button } from "@/shared/ui/Button";
import { RadioField } from "@/shared/ui/RadioField";
import { EVENT_SORTS, eventListHref, type EventListFilter, type EventSort } from "./eventListFilter";

/** 정렬 고르기 */
export function EventSortSheet({ filter }: { filter: EventListFilter }) {
  const router = useRouter();
  const [open, setOpen] = useState(false);
  const [sort, setSort] = useState(filter.sort);

  return (
    <>
      <Button
        variant="tertiary"
        size="medium"
        aria-haspopup="dialog"
        trailingIcon={<ChevronDown aria-hidden className="size-icon-md" />}
        onClick={() => {
          setSort(filter.sort);
          setOpen(true);
        }}
      >
        {EVENT_SORTS[filter.sort]}
      </Button>
      <BottomSheet
        open={open}
        title="정렬"
        onClose={() => setOpen(false)}
        footer={
          <Button
            fullWidth
            onClick={() => {
              setOpen(false);
              router.push(eventListHref(filter, { sort }), { scroll: false });
            }}
          >
            적용하기
          </Button>
        }
      >
        <fieldset>
          <legend className="sr-only">정렬</legend>
          {(Object.keys(EVENT_SORTS) as EventSort[]).map((each) => (
            <RadioField key={each} name="sort" label={EVENT_SORTS[each]} checked={sort === each} onChange={() => setSort(each)} />
          ))}
        </fieldset>
      </BottomSheet>
    </>
  );
}
