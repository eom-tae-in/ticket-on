import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/shared/api/ApiError";
import { renderWithQuery } from "@/shared/test/renderWithQuery";
import { startSeatHold } from "./seatHoldApi";
import { SessionSelectionScreen } from "./SessionSelectionScreen";
import { testEvent, testHold, testSession } from "./testEvent";

const push = vi.fn();
vi.mock("next/navigation", () => ({ useRouter: () => ({ push }) }));
vi.mock("./seatHoldApi", () => ({ startSeatHold: vi.fn() }));

beforeEach(() => {
  vi.resetAllMocks();
  vi.mocked(startSeatHold).mockResolvedValue(testHold());
});

const next = (name = "좌석 선택") => screen.getByRole("button", { name });

describe("회차 선택", () => {
  it("그날 회차가 여럿이면 하나를 골라야 좌석 선택으로 넘어간다", async () => {
    renderWithQuery(<SessionSelectionScreen event={testEvent({ sessions: [testSession(1, { startTime: "15:00" }), testSession(2)] })} />);
    expect(next()).toBeDisabled();

    await userEvent.click(screen.getByRole("radio", { name: /19:30/ }));
    await userEvent.click(next());

    expect(startSeatHold).toHaveBeenCalledWith({ publicAddress: "abc", sessionIds: [2], bundleProductId: undefined });
    expect(push).toHaveBeenCalledWith("/events/abc/booking/seats?sessions=2");
  });

  it("매진된 회차와 마감된 회차는 고를 수 없고, 남은 하나를 미리 고른다", () => {
    const sessions = [
      testSession(1, { startTime: "11:00", badge: "SOLD_OUT", remaining: 0 }),
      testSession(2, { startTime: "15:00", status: "SALES_CLOSED", remaining: null }),
      testSession(3),
    ];
    renderWithQuery(<SessionSelectionScreen event={testEvent({ sessions })} />);

    expect(screen.getByRole("radio", { name: /11:00.*매진/ })).toBeDisabled();
    expect(screen.getByRole("radio", { name: /15:00.*예매 마감/ })).toBeDisabled();
    expect(screen.getByRole("radio", { name: /19:30.*잔여 42석/ })).toBeChecked();
  });

  it("나이가 모자라면 까닭을 보이고 넘어가지 않는다", async () => {
    vi.mocked(startSeatHold).mockRejectedValue(new ApiError("이 공연은 만 15세 이상만 예매할 수 있습니다.", 403, "AGE_RESTRICTED", {}));
    renderWithQuery(<SessionSelectionScreen event={testEvent({ minimumAge: 15 })} />);

    await userEvent.click(next());

    expect(await screen.findByText("이 공연은 만 15세 이상만 예매할 수 있습니다.")).toBeVisible();
    expect(push).not.toHaveBeenCalled();
  });

  it("묶음권은 날짜마다 회차를 하나씩 고르고 매수 선택으로 간다", async () => {
    const dates = ["2026-08-28", "2026-08-29"];
    const event = testEvent({
      sessionMode: "ALL_DAY",
      sessions: dates.map((date, index) => testSession(index + 1, { date, startTime: null })),
      zones: [{ zoneId: 1, kind: "QUANTITY", name: "일반", color: "#8E4EC6", lowestPrice: 35000, highestPrice: 35000 }],
      bundles: [{ bundleProductId: 5, name: "2일권", dates, zoneIds: [1], discountRate: 10, startingPrice: 63000 }],
    });
    renderWithQuery(<SessionSelectionScreen event={event} />);

    await userEvent.click(screen.getByRole("radio", { name: /2일권/ }));
    await userEvent.click(next("매수 선택"));

    expect(push).toHaveBeenCalledWith("/events/abc/booking/quantity?sessions=1-2&bundle=5");
  });
});
