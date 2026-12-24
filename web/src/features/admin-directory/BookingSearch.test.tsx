import { fireEvent, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { renderWithQuery } from "@/shared/test/renderWithQuery";
import { BookingSearch } from "./BookingSearch";
import { findBookings, getAdminBooking, registerCancellationInquiry, type AdminBooking } from "./directoryApi";

const router = vi.hoisted(() => ({ push: vi.fn() }));
vi.mock("next/navigation", () => ({ useRouter: () => router }));
vi.mock("./directoryApi", async (importOriginal) => ({
  ...(await importOriginal<typeof import("./directoryApi")>()),
  findBookings: vi.fn(),
  getAdminBooking: vi.fn(),
  registerCancellationInquiry: vi.fn(),
}));

const BOOKING: AdminBooking = {
  bookingId: 5,
  bookingNumber: "...0134",
  eventTitle: "여름의 끝",
  audienceEmail: "seoyun@example.com",
  bookedAt: "2026-03-01T10:00:00+09:00",
  paidAmount: 40000,
  tickets: [
    {
      ticketId: 1,
      label: "R석 4열 5번",
      sessions: [{ date: "2026-03-15", startTime: "19:30", forfeited: false, cancelled: false, entered: false }],
      paidAmount: 40000,
    },
  ],
};

async function search(changes: Partial<AdminBooking> = {}) {
  vi.mocked(findBookings).mockResolvedValue({
    bookings: [
      {
        bookingId: 5,
        bookingNumber: "...0134",
        eventTitle: "여름의 끝",
        audienceEmail: "seoyun@example.com",
        bookedAt: BOOKING.bookedAt,
        firstDate: "2026-03-15",
        tickets: 1,
        liveTickets: 1,
      },
    ],
    more: false,
  });
  vi.mocked(getAdminBooking).mockResolvedValue({ ...BOOKING, ...changes });
  renderWithQuery(<BookingSearch />);
  await userEvent.type(screen.getByRole("textbox", { name: "예매번호 또는 이메일" }), "202603010134");
  await userEvent.click(screen.getByRole("button", { name: "찾기" }));
  await screen.findByRole("heading", { name: "예매 ...0134" });
}

beforeEach(() => vi.resetAllMocks());

describe("예매 찾기", () => {
  it("하나만 찾으면 바로 열고, 문의한 때를 적어 취소 문의를 등록한다", async () => {
    vi.mocked(registerCancellationInquiry).mockResolvedValue(9);
    await search();
    await userEvent.click(screen.getByRole("button", { name: "취소 문의 등록" }));
    fireEvent.change(screen.getByLabelText("문의한 날"), { target: { value: "2026-03-10" } });
    fireEvent.change(screen.getByLabelText("문의한 시각"), { target: { value: "23:50" } });
    await userEvent.type(screen.getByRole("textbox", { name: "문의 내용" }), "취소 버튼을 눌렀는데 오류가 남");
    await userEvent.click(screen.getByRole("button", { name: "등록하기" }));

    expect(registerCancellationInquiry).toHaveBeenCalledWith(5, {
      inquiredAt: "2026-03-10T23:50:00+09:00",
      errorDescription: "취소 버튼을 눌렀는데 오류가 남",
    });
    await waitFor(() => expect(router.push).toHaveBeenCalledWith(expect.stringMatching(/\/9$/)));
  });

  it("기다리는 문의가 있으면 새로 등록하지 않고 그 문의로 간다", async () => {
    await search({ waitingInquiryId: 9 });
    expect(screen.getByRole("link", { name: "문의 처리하기" })).toHaveAttribute("href", expect.stringMatching(/\/9$/));
    expect(screen.queryByRole("button", { name: "취소 문의 등록" })).toBeNull();
  });

  it("모두 취소한 예매에는 취소 문의를 등록하지 않는다", async () => {
    await search({ tickets: [{ ...BOOKING.tickets[0], cancellationReason: "관객 취소" }] });
    expect(screen.queryByRole("button", { name: "취소 문의 등록" })).toBeNull();
  });
});
