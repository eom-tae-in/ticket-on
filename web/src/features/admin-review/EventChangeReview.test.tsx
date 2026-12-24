import { screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { renderWithQuery } from "@/shared/test/renderWithQuery";
import { approveEventChange, getEventChangeReview, rejectEventChange, type EventChangeReview as Review } from "./adminReviewApi";
import { EventChangeReview } from "./EventChangeReview";

const push = vi.fn();
vi.mock("next/navigation", () => ({ useRouter: () => ({ push }) }));
vi.mock("./adminReviewApi", async (importOriginal) => ({
  ...(await importOriginal<typeof import("./adminReviewApi")>()),
  getEventChangeReview: vi.fn(),
  approveEventChange: vi.fn(),
  rejectEventChange: vi.fn(),
}));

const POSTPONEMENT: Review = {
  requestId: 5,
  kind: "POSTPONEMENT",
  organizerName: "극단 새벽",
  eventTitle: "새벽의 끝",
  sessions: [
    {
      sessionId: 30,
      before: { date: "2026-03-21", startTime: "14:00", endTime: "16:00" },
      after: { date: "2026-03-28", startTime: "14:00", endTime: "16:00" },
    },
  ],
  reason: "극장 설비 고장",
  requestedAt: "2026-03-10T10:00:00+09:00",
  bookingTickets: 48,
  invitationTickets: 0,
  newFloorPlan: false,
  reassignment: { groups: [], shortages: [] },
  status: "REQUESTED",
};

describe("연기 · 장소 변경 승인", () => {
  beforeEach(() => {
    vi.resetAllMocks();
    vi.mocked(getEventChangeReview).mockResolvedValue(POSTPONEMENT);
  });

  it("바뀌기 전과 뒤를 보고 승인한다", async () => {
    renderWithQuery(<EventChangeReview requestId={5} />);

    expect(await screen.findByText("3/28 (토) 14:00 – 16:00")).toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: "승인" }));
    await userEvent.click(screen.getByRole("button", { name: "승인하기" }));

    expect(approveEventChange).toHaveBeenCalledWith(5);
    await waitFor(() => expect(push).toHaveBeenCalledWith("/admin"));
    expect(screen.getByText("연기를 승인했습니다")).toBeInTheDocument();
  });

  it("반려하려면 사유를 적는다", async () => {
    renderWithQuery(<EventChangeReview requestId={5} />);

    await userEvent.click(await screen.findByRole("button", { name: "반려" }));
    expect(screen.getByRole("button", { name: "반려하기" })).toBeDisabled();
    await userEvent.type(screen.getByLabelText("반려 사유"), "대관 확인서를 보내 주세요.");
    await userEvent.click(screen.getByRole("button", { name: "반려하기" }));

    expect(rejectEventChange).toHaveBeenCalledWith(5, "대관 확인서를 보내 주세요.");
  });

  it("장소 변경은 재배정을 함께 보이고, 자리가 모자라면 승인을 막는다", async () => {
    const session = { date: "2026-03-15", startTime: "19:30" };
    vi.mocked(getEventChangeReview).mockResolvedValue({
      ...POSTPONEMENT,
      kind: "VENUE_CHANGE",
      sessions: [],
      venue: { before: { name: "새벽 소극장", address: "종로구 1" }, after: { name: "소극장 물결", address: "종로구 12" } },
      newFloorPlan: true,
      reassignment: {
        groups: [
          {
            invitation: false,
            number: "...0091",
            sessionId: 30,
            session,
            zoneName: "R석",
            seats: [5, 6].map((number) => ({ ticketId: number, oldSeat: `4열 ${number}번`, newSeatId: number, newSeat: `3열 ${number + 2}번` })),
          },
        ],
        shortages: [{ sessionId: 31, session, zoneName: "S석", tickets: 3, seats: 2 }],
      },
    });
    renderWithQuery(<EventChangeReview requestId={5} />);

    expect(await screen.findByRole("table", { name: "좌석 재배정" })).toHaveTextContent("예매 …0091 2장3/15 (일) 19:30R석 4열 5–6번R석 3열 7–8번");
    expect(screen.getByRole("button", { name: "승인" })).toBeDisabled();
  });
});
