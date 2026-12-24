import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { renderWithQuery } from "@/shared/test/renderWithQuery";
import { QuantityScreen } from "./QuantityScreen";
import { chooseQuantity, getSeatSelection, startSeatHold, type ZoneChoice } from "./seatHoldApi";
import { testEvent, testHold, testTicket } from "./testEvent";

vi.mock("next/navigation", () => ({ useRouter: () => ({}) }));
vi.mock("./seatHoldApi");

const zone = (zoneId: number, name: string, remaining: number): ZoneChoice => ({
  zoneId,
  kind: "QUANTITY",
  name,
  color: "#8E4EC6",
  regularPrice: 50000,
  currentPrice: 50000,
  remaining,
});

function show(...zones: ZoneChoice[]) {
  vi.mocked(getSeatSelection).mockResolvedValue({ secondsLeft: 600, zones, blocks: [] });
  renderWithQuery(<QuantityScreen event={testEvent()} target={{ publicAddress: "abc", sessionIds: [1] }} />);
}

beforeEach(() => {
  vi.resetAllMocks();
  vi.mocked(startSeatHold).mockResolvedValue(testHold());
  vi.mocked(chooseQuantity).mockImplementation(async (_holdId, zoneId, count) => testHold(Array.from({ length: count }, () => testTicket({ zoneId }))));
});

describe("매수 선택", () => {
  it("구역을 고르면 한 장부터 담고, 최대 매수까지만 늘린다", async () => {
    show(zone(1, "일반", 100), zone(2, "VIP", 100));

    await userEvent.click(await screen.findByRole("radio", { name: "VIP" }));
    expect(chooseQuantity).toHaveBeenLastCalledWith(900, 2, 1);
    await userEvent.click(screen.getByRole("button", { name: "한 장 더하기" }));

    expect(await screen.findByRole("link", { name: "다음 (2매)" })).toHaveAttribute("href", "/events/abc/booking/payment?sessions=1");
    expect(screen.getByText("합계").nextSibling).toHaveTextContent("100,000원");
    expect(screen.getByRole("button", { name: "한 장 더하기" })).toBeDisabled();
  });

  it("다른 구역을 고르면 매수를 그대로 옮긴다", async () => {
    vi.mocked(startSeatHold).mockResolvedValue(testHold([testTicket(), testTicket()]));
    show(zone(1, "일반", 100), zone(2, "VIP", 100));

    await userEvent.click(await screen.findByRole("radio", { name: "VIP" }));

    expect(chooseQuantity).toHaveBeenCalledWith(900, 2, 2);
  });

  it("매진된 구역은 고를 수 없고, 남은 자리가 모자라면 그만큼만 고른다", async () => {
    show(zone(1, "일반", 0), zone(2, "VIP", 1));
    vi.mocked(chooseQuantity).mockImplementation(async (_holdId, zoneId) => {
      vi.mocked(getSeatSelection).mockResolvedValue({ secondsLeft: 600, zones: [zone(1, "일반", 0), zone(2, "VIP", 0)], blocks: [] });
      return testHold([testTicket({ zoneId })]);
    });

    expect(await screen.findByRole("radio", { name: /일반/ })).toBeDisabled();
    expect(screen.getByText("남은 자리가 1장이라 그만큼만 고를 수 있습니다.")).toBeVisible();
    await userEvent.click(screen.getByRole("radio", { name: "VIP" }));

    expect(await screen.findByRole("link", { name: "다음 (1매)" })).toBeVisible();
    expect(screen.getByRole("button", { name: "한 장 더하기" })).toBeDisabled();
  });
});
