"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import { Tag } from "lucide-react";
import { useState } from "react";
import { Breadcrumb } from "@/shared/layout/Breadcrumb";
import { QueryView } from "@/shared/layout/QueryView";
import { formatMonthDayWeekday } from "@/shared/lib/koreanTime";
import { formatNumber } from "@/shared/lib/money";
import { EVENTS } from "@/shared/navigation/adminPages";
import { Button } from "@/shared/ui/Button";
import { EmptyState } from "@/shared/ui/EmptyState";
import { FormDialog } from "@/shared/ui/FormDialog";
import { PageHeader } from "@/shared/ui/PageHeader";
import { Table, TableCell, TableRow } from "@/shared/ui/Table";
import { useToast } from "@/shared/ui/Toast";
import { getOtherGenres, promoteCategory, type OtherGenre } from "./directoryApi";

const COLUMNS = [
  { label: "적은 장르" },
  { label: "유형", width: "w-[120px]" },
  { label: "쓴 행사", align: "end", width: "w-[120px]" },
  { label: "최근", width: "w-[160px]" },
  { label: "정식 카테고리로", hidden: true, width: "w-[200px]" },
] as const;

const GENRES_KEY = ["admin", "other-genres"];

const TYPES: Record<OtherGenre["type"], string> = { PERFORMANCE: "공연", EXHIBITION: "전시", FESTIVAL: "페스티벌" };

/** 기타 카테고리 — 많이 적힌 장르를 정식 카테고리로 올린다 */
export function OtherCategories() {
  const queryClient = useQueryClient();
  const showToast = useToast();
  const [promoting, setPromoting] = useState<OtherGenre>();
  const genres = useQuery({ queryKey: GENRES_KEY, queryFn: getOtherGenres });

  return (
    <>
      <PageHeader
        breadcrumb={<Breadcrumb parent={EVENTS} current="기타 카테고리" />}
        title="기타 카테고리"
        description="주최자가 직접 적은 장르입니다"
      />
      <QueryView query={genres}>
        {(list) =>
          list.length === 0 ? (
            <EmptyState icon={Tag} title="직접 적은 장르가 없습니다" />
          ) : (
            <Table label="직접 적은 장르" columns={COLUMNS}>
              {list.map((genre) => (
                <TableRow key={`${genre.type}-${genre.name}`}>
                  <TableCell primary>{genre.name}</TableCell>
                  <TableCell>{TYPES[genre.type]}</TableCell>
                  <TableCell align="end">{formatNumber(genre.events)}개</TableCell>
                  <TableCell>{formatMonthDayWeekday(genre.lastUsedOn)}</TableCell>
                  <TableCell align="end">
                    <Button variant="tertiary" size="medium" onClick={() => setPromoting(genre)}>
                      정식 카테고리로
                    </Button>
                  </TableCell>
                </TableRow>
              ))}
            </Table>
          )
        }
      </QueryView>
      {promoting && (
        <FormDialog
          title={`'${promoting.name}' 장르를 ${TYPES[promoting.type]}의 정식 카테고리로 올릴까요?`}
          submitLabel="올리기"
          onClose={() => setPromoting(undefined)}
          onSubmit={async () => {
            await promoteCategory(promoting);
            await queryClient.invalidateQueries({ queryKey: GENRES_KEY });
            showToast("정식 카테고리로 올렸습니다", "success");
          }}
        >
          {() => <p>주최자가 새 행사를 만들 때 고를 수 있습니다. 이미 만든 행사는 바뀌지 않습니다.</p>}
        </FormDialog>
      )}
    </>
  );
}
