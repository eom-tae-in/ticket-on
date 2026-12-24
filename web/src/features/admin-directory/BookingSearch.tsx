"use client";

import { useMutation, useQuery } from "@tanstack/react-query";
import { SearchX } from "lucide-react";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { Card } from "@/shared/layout/Card";
import { FactBox } from "@/shared/layout/FactBox";
import { QueryView } from "@/shared/layout/QueryView";
import { TwoColumns } from "@/shared/layout/TwoColumns";
import { textOf } from "@/shared/lib/fieldValues";
import { formatMonthDayWeekday, formatTime, koreanToday } from "@/shared/lib/koreanTime";
import { formatNumber, formatWon } from "@/shared/lib/money";
import { cancellationInquiryPage, informationRequestPage } from "@/shared/navigation/adminPages";
import { sessionsText } from "@/shared/ticket/ticketSessions";
import { Banner } from "@/shared/ui/Banner";
import { Button, ButtonLink } from "@/shared/ui/Button";
import { EmptyState } from "@/shared/ui/EmptyState";
import { FormDialog } from "@/shared/ui/FormDialog";
import { PageHeader } from "@/shared/ui/PageHeader";
import { SummaryRow } from "@/shared/ui/SummaryRow";
import { Table, TableCell, TableRow } from "@/shared/ui/Table";
import { TextArea } from "@/shared/ui/TextArea";
import { TextField } from "@/shared/ui/TextField";
import {
  findBookings,
  getAdminBooking,
  registerCancellationInquiry,
  registerInformationRequest,
  type AdminBooking,
  type FoundBooking,
} from "./directoryApi";
import { SearchForm } from "./SearchForm";

const COLUMNS = [
  { label: "예매" },
  { label: "공연", width: "w-[130px]" },
  { label: "표", align: "end", width: "w-[110px]" },
  { label: "열기", hidden: true, width: "w-[100px]" },
] as const;

/** 예매 찾기 — 오류로 취소하지 못한 문의와 분쟁의 정보 제공 요청을 여기서 등록한다 */
export function BookingSearch() {
  const [bookingId, setBookingId] = useState<number>();
  const search = useMutation({
    mutationFn: findBookings,
    onSuccess: ({ bookings }) => setBookingId(bookings.length === 1 ? bookings[0].bookingId : undefined),
  });
  const found = search.data;

  return (
    <>
      <PageHeader title="예매 찾기" description="예매번호 또는 이메일로 찾습니다" />
      <div className="flex flex-col gap-xl">
        <SearchForm
          label="예매번호 또는 이메일"
          pending={search.isPending}
          error={search.error?.message}
          onSearch={(keyword) => search.mutate(keyword)}
        />
        {found &&
          (found.bookings.length === 0 ? (
            <EmptyState icon={SearchX} title="예매를 찾지 못했습니다" description="예매번호나 이메일 전체가 맞는지 확인해 주세요." />
          ) : (
            <TwoColumns
              main={
                <div className="flex flex-col gap-sm">
                  <FoundBookings bookings={found.bookings} chosen={bookingId} onChoose={setBookingId} />
                  {found.more && (
                    <p className="text-caption text-text-secondary">최근 예매만 보입니다. 더 오래된 예매는 예매번호로 찾아 주세요.</p>
                  )}
                </div>
              }
              side={bookingId && <BookingCard key={bookingId} bookingId={bookingId} />}
            />
          ))}
      </div>
    </>
  );
}

type FoundBookingsProps = { bookings: readonly FoundBooking[]; chosen?: number; onChoose: (bookingId: number) => void };

function FoundBookings({ bookings, chosen, onChoose }: FoundBookingsProps) {
  return (
    <Table label="찾은 예매" columns={COLUMNS}>
      {bookings.map(({ bookingId, bookingNumber, eventTitle, audienceEmail, firstDate, tickets, liveTickets }) => (
        <TableRow key={bookingId}>
          <TableCell primary caption={`${bookingNumber} · ${audienceEmail ?? "탈퇴한 관객"}`}>
            {eventTitle}
          </TableCell>
          <TableCell>{formatMonthDayWeekday(firstDate)}</TableCell>
          <TableCell align="end">
            {formatNumber(liveTickets)}장{liveTickets < tickets && ` / ${formatNumber(tickets)}`}
          </TableCell>
          <TableCell align="end">
            <Button variant="tertiary" size="medium" aria-pressed={chosen === bookingId} onClick={() => onChoose(bookingId)}>
              보기
            </Button>
          </TableCell>
        </TableRow>
      ))}
    </Table>
  );
}

function BookingCard({ bookingId }: { bookingId: number }) {
  const [registering, setRegistering] = useState<"cancellation" | "information">();
  const booking = useQuery({
    queryKey: ["admin", "booking", bookingId],
    queryFn: () => getAdminBooking(bookingId),
    refetchOnMount: "always",
  });
  return (
    <QueryView query={booking}>
      {(data) => (
        <Card title={`예매 ${data.bookingNumber}`}>
          <p className="text-body-medium text-text-primary">{data.eventTitle}</p>
          <BookingFacts booking={data} />
          {data.waitingInquiryId ? (
            <Banner
              tone="warning"
              title="기다리는 취소 문의가 있습니다"
              action={
                <ButtonLink href={cancellationInquiryPage(data.waitingInquiryId)} variant="tertiary" size="medium">
                  문의 처리하기
                </ButtonLink>
              }
            />
          ) : (
            data.tickets.some((ticket) => !ticket.cancellationReason) && (
              <Button size="medium" onClick={() => setRegistering("cancellation")}>
                취소 문의 등록
              </Button>
            )
          )}
          <Button variant="secondary" size="medium" onClick={() => setRegistering("information")}>
            주최자 정보 제공 요청 등록
          </Button>
          {registering === "cancellation" && <CancellationInquiryDialog bookingId={bookingId} onClose={() => setRegistering(undefined)} />}
          {registering === "information" && <InformationRequestDialog bookingId={bookingId} onClose={() => setRegistering(undefined)} />}
        </Card>
      )}
    </QueryView>
  );
}

function BookingFacts({ booking: { audienceEmail, bookedAt, bundleName, tickets, paidAmount } }: { booking: AdminBooking }) {
  return (
    <FactBox>
      <SummaryRow label="예매자" wrap>
        {audienceEmail ?? "탈퇴한 관객"}
      </SummaryRow>
      <SummaryRow label="예매한 때">
        {formatMonthDayWeekday(bookedAt)} {formatTime(bookedAt)}
      </SummaryRow>
      {bundleName && <SummaryRow label="묶음권">{bundleName}</SummaryRow>}
      {tickets.map((ticket) => (
        <SummaryRow key={ticket.ticketId} label={ticket.label} wrap>
          {sessionsText(ticket.sessions)}
          <span className="block text-caption text-text-secondary">
            {ticket.cancellationReason ? `취소됨 (${ticket.cancellationReason})` : formatWon(ticket.paidAmount)}
          </span>
        </SummaryRow>
      ))}
      <SummaryRow label="결제한 금액">{formatWon(paidAmount)}</SummaryRow>
    </FactBox>
  );
}

type RegisterDialogProps = { bookingId: number; onClose: () => void };

/** 메일로 받은 문의를 처리 목록에 올린다. 공제는 문의한 때를 기준으로 계산한다 */
function CancellationInquiryDialog({ bookingId, onClose }: RegisterDialogProps) {
  const router = useRouter();
  const today = koreanToday();
  return (
    <FormDialog
      title="취소 문의 등록"
      submitLabel="등록하기"
      onClose={onClose}
      onSubmit={async (values) => {
        const inquiryId = await registerCancellationInquiry(bookingId, {
          inquiredAt: `${values.get("date")}T${values.get("time")}:00+09:00`,
          errorDescription: textOf(values, "errorDescription").trim(),
        });
        router.push(cancellationInquiryPage(inquiryId));
      }}
    >
      {(fieldErrors) => (
        <>
          <div className="grid grid-cols-2 items-start gap-md">
            <TextField
              size="medium"
              type="date"
              name="date"
              label="문의한 날"
              max={today}
              defaultValue={today}
              error={fieldErrors.inquiredAt}
            />
            <TextField size="medium" type="time" name="time" label="문의한 시각" required />
          </div>
          <TextArea
            name="errorDescription"
            label="문의 내용"
            helper="언제 무엇을 하다 어떤 오류가 났는지"
            error={fieldErrors.errorDescription}
          />
        </>
      )}
    </FormDialog>
  );
}

/** 분쟁이 생겼을 때 비사업자 주최자의 정보를 달라는 요청 (docs/13) */
function InformationRequestDialog({ bookingId, onClose }: RegisterDialogProps) {
  const router = useRouter();
  return (
    <FormDialog
      title="주최자 정보 제공 요청 등록"
      submitLabel="등록하기"
      onClose={onClose}
      onSubmit={async (values) => {
        const requestId = await registerInformationRequest(bookingId, {
          requester: textOf(values, "requester").trim(),
          caseNumber: textOf(values, "caseNumber").trim() || null,
        });
        router.push(informationRequestPage(requestId));
      }}
    >
      {(fieldErrors) => (
        <>
          <p>등록하면 처리 목록에 올라가고, 근거를 확인한 뒤에 관객에게 보냅니다.</p>
          <TextField
            size="medium"
            name="requester"
            label="요청한 곳"
            placeholder="한국소비자원"
            autoComplete="off"
            error={fieldErrors.requester}
          />
          <TextField size="medium" name="caseNumber" label="사건번호 (선택)" autoComplete="off" error={fieldErrors.caseNumber} />
        </>
      )}
    </FormDialog>
  );
}
