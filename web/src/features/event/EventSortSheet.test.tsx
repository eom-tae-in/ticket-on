import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, expect, it, vi } from "vitest";
import { eventListFilterOf } from "./eventListFilter";
import { EventSortSheet } from "./EventSortSheet";

const push = vi.fn();
vi.mock("next/navigation", () => ({ useRouter: () => ({ push }) }));

beforeEach(() => {
  // jsdom에는 dialog를 여닫는 동작이 없다
  HTMLDialogElement.prototype.showModal = function () {
    this.open = true;
  };
  HTMLDialogElement.prototype.close = function () {
    this.open = false;
  };
});

it("정렬은 [적용하기]를 눌러야 바뀌고, 고른 유형은 그대로다", async () => {
  render(<EventSortSheet filter={eventListFilterOf({ type: "PERFORMANCE", page: "2" })} />);

  await userEvent.click(screen.getByRole("button", { name: "공연일순" }));
  expect(screen.getByRole("radio", { name: "공연일순" })).toBeChecked();
  await userEvent.click(screen.getByRole("radio", { name: "최신 등록순" }));
  expect(push).not.toHaveBeenCalled();
  await userEvent.click(screen.getByRole("button", { name: "적용하기" }));

  expect(push).toHaveBeenCalledWith("/?type=PERFORMANCE&sort=NEWEST", { scroll: false });
});
