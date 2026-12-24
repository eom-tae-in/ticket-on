import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it } from "vitest";
import { ToastProvider } from "@/shared/ui/Toast";
import { InvitationTickets, type InvitationLine, type OpenedInvitation } from "./InvitationTickets";

const line = (number: number, change: Partial<InvitationLine> = {}): InvitationLine => ({
  place: `2열 ${number}번`,
  zoneName: "R석",
  number: `0091-${number}`,
  status: "VALID",
  statusLabel: "유효",
  enteredSessionIds: [],
  qrKey: `key-${number}`,
  ...change,
});
const GROUP: OpenedInvitation = {
  kind: "GROUP",
  recipient: "도서출판 오늘",
  eventTitle: "여름의 끝",
  venueName: "대학로 소극장 늘봄",
  sessions: [{ sessionId: 1, date: "2027-03-14", startTime: "15:00", cancelled: false }],
  tickets: [line(1, { status: "ENTERED", statusLabel: "입장 완료", enteredSessionIds: [1] }), line(2), line(3, { status: "CANCELLED", statusLabel: "회수됨", qrKey: null })],
};

const renderInvitation = (invitation: OpenedInvitation) =>
  render(
    <ToastProvider>
      <InvitationTickets invitation={invitation} />
    </ToastProvider>,
  );

describe("초대권 링크", () => {
  it("단체는 좌석마다 한 줄이고, 회수된 줄은 버튼 없이 남는다", () => {
    renderInvitation(GROUP);

    expect(screen.getByRole("heading", { name: "도서출판 오늘 · 2석" })).toBeVisible();
    expect(screen.getByText("회수 1")).toBeVisible();
    const [entered, valid, recalled] = screen.getAllByRole("listitem");
    expect(entered).toHaveTextContent("입장 완료");
    expect(valid).not.toHaveTextContent("입장 완료");
    expect(recalled).toHaveTextContent("회수됨");
    expect(within(recalled).queryByRole("button")).not.toBeInTheDocument();
  });

  it("여러 날 초대권은 오늘 찍은 것만 입장 완료다", () => {
    renderInvitation({
      ...GROUP,
      sessions: ["2027-03-14", "2027-03-15"].map((date, index) => ({ sessionId: index + 1, date, cancelled: false })),
      tickets: [line(1, { status: "ENTERED", statusLabel: "입장 완료", enteredSessionIds: [1] })],
    });

    expect(screen.queryByText("✓ 입장 완료")).not.toBeInTheDocument();
  });

  it("누른 티켓부터 QR을 넘겨 보인다", async () => {
    renderInvitation(GROUP);
    await userEvent.click(screen.getByRole("button", { name: "R석 2열 2번 QR 보기" }));

    expect(screen.getByRole("dialog", { name: "차례로 넘기기" })).toHaveTextContent("2 / 2");
    expect(screen.getByRole("img", { name: "R석 2열 2번 입장 QR" })).toBeVisible();
  });

  it("개별은 그 한 장의 QR만 보인다", () => {
    renderInvitation({ ...GROUP, kind: "INDIVIDUAL", tickets: [line(1)] });

    expect(screen.getByRole("img", { name: "R석 2열 1번 입장 QR" })).toBeVisible();
    expect(screen.queryByRole("button")).not.toBeInTheDocument();
  });
});
