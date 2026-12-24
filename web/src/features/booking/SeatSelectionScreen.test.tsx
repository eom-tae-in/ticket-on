import { screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/shared/api/ApiError";
import { renderWithQuery } from "@/shared/test/renderWithQuery";
import { cancelRegularPrice, getSeatHold, getSeatSelection, holdSeat, releaseSeat, startSeatHold } from "./seatHoldApi";
import { SeatSelectionScreen } from "./SeatSelectionScreen";
import { testEvent, testHold, testSelection, testTicket } from "./testEvent";

vi.mock("next/navigation", () => ({ useRouter: () => ({}) }));
vi.mock("./seatHoldApi");

beforeEach(() => {
  vi.resetAllMocks();
  // 배치도는 창의 크기를 알아야 그려진다
  vi.stubGlobal(
    "ResizeObserver",
    class {
      constructor(private readonly callback: (entries: { contentRect: { width: number; height: number } }[]) => void) {}
      observe() {
        this.callback([{ contentRect: { width: 360, height: 300 } }]);
      }
      disconnect() {}
    },
  );
  vi.mocked(startSeatHold).mockResolvedValue(testHold());
  vi.mocked(getSeatSelection).mockResolvedValue(testSelection("AVAILABLE", "AVAILABLE", "AVAILABLE", "UNAVAILABLE"));
});

const target = { publicAddress: "abc", sessionIds: [1] };

/** 좌석이 보일 때까지 기다리고, 키보드로 고르는 사람처럼 Enter로 누른다 */
async function show() {
  renderWithQuery(<SeatSelectionScreen event={testEvent()} target={target} />);
  await screen.findAllByRole("button", { name: /^R석 50,000원/, pressed: false });
}

function seat(seatId: number): HTMLElement {
  return document.querySelector<HTMLElement>(`[data-seat-id="${seatId}"]`)!;
}

async function press(seatId: number) {
  seat(seatId).focus();
  await userEvent.keyboard("{Enter}");
}

describe("좌석 선택", () => {
  it("누르면 자리를 잡고, 다시 누르면 놓는다", async () => {
    vi.mocked(holdSeat).mockResolvedValue(testHold([testTicket({ seatId: 1 })]));
    vi.mocked(releaseSeat).mockResolvedValue(testHold());
    await show();

    await press(1);
    expect(await screen.findByRole("link", { name: "다음 (1석)" })).toHaveAttribute("href", "/events/abc/booking/payment?sessions=1");
    expect(seat(1)).toHaveAttribute("aria-pressed", "true");

    await press(1);
    expect(await screen.findByText("좌석을 골라 주세요")).toBeVisible();
    expect(releaseSeat).toHaveBeenCalledWith(900, 1);
    expect(seat(1)).toHaveAttribute("aria-pressed", "false");
  });

  it("다른 관객이 먼저 고른 좌석은 알리고 바로 회색으로 바꾼다", async () => {
    vi.mocked(holdSeat).mockRejectedValue(new ApiError("다른 관객이 먼저 고른 좌석입니다.", 409, "SEAT_ALREADY_TAKEN", {}));
    await show();

    await press(2);

    expect(await screen.findByText("다른 관객이 먼저 고른 좌석입니다.")).toBeVisible();
    await waitFor(() => expect(seat(2)).toHaveAccessibleName("R석 50,000원, 선택할 수 없음"));
    expect(screen.getByText("좌석을 골라 주세요")).toBeVisible();
  });

  it("고를 수 없는 좌석과 최대 매수를 넘는 좌석은 서버에 묻지 않는다", async () => {
    vi.mocked(startSeatHold).mockResolvedValue(testHold([testTicket({ seatId: 1 }), testTicket({ seatId: 2 })]));
    await show();

    await press(4);
    await press(3);

    expect(await screen.findByText("한 번에 최대 2매까지 고를 수 있습니다")).toBeVisible();
    expect(holdSeat).not.toHaveBeenCalled();
  });

  it("화살표로 옆 좌석으로 옮긴다", async () => {
    await show();
    seat(1).focus();

    await userEvent.keyboard("{ArrowRight}");

    expect(seat(2)).toHaveFocus();
  });

  it("고르는 사이 조기예매가 마감되면 정가로 살지 묻고, 취소하면 그 좌석만 놓는다", async () => {
    vi.mocked(startSeatHold).mockResolvedValue(testHold([testTicket({ seatId: 1, awaitsRegularPriceConfirmation: true })]));
    vi.mocked(cancelRegularPrice).mockResolvedValue(testHold());
    renderWithQuery(<SeatSelectionScreen event={testEvent()} target={target} />);

    expect(await screen.findByText("정가 50,000원으로 진행하시겠습니까?")).toBeVisible();
    await userEvent.click(screen.getByRole("button", { name: "좌석 취소" }));

    expect(await screen.findByText("좌석을 골라 주세요")).toBeVisible();
    expect(cancelRegularPrice).toHaveBeenCalledWith(900);
  });

  it("시간이 다 되면 서버에 확인하고, 새로 시작한다", async () => {
    vi.mocked(startSeatHold)
      .mockResolvedValueOnce(testHold([testTicket({ seatId: 1 })], { secondsLeft: 0 }))
      .mockResolvedValue(testHold([], { holdId: 901 }));
    vi.mocked(getSeatHold).mockRejectedValue(new ApiError("시간이 초과되어 좌석이 해제되었습니다", 410, "SEAT_HOLD_EXPIRED", {}));
    renderWithQuery(<SeatSelectionScreen event={testEvent()} target={target} />);

    await userEvent.click(await screen.findByRole("button", { name: "다시 선택하기" }));

    expect(await screen.findByText("좌석을 골라 주세요")).toBeVisible();
    expect(screen.queryByRole("button", { name: "다시 선택하기" })).not.toBeInTheDocument();
  });
});
