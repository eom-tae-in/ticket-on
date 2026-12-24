import { screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/shared/api/ApiError";
import type { FloorPlan } from "@/shared/event/organizerEventApi";
import { renderWithQuery } from "@/shared/test/renderWithQuery";
import { getInvitablePlaces, getRecommendedSeats, issueInvitations } from "./invitationApi";
import { InvitationIssueForm } from "./InvitationIssueForm";

vi.mock("next/navigation", () => ({ useRouter: () => ({ push: vi.fn() }) }));
vi.mock("./invitationApi", async (importOriginal) => ({
  ...(await importOriginal<typeof import("./invitationApi")>()),
  getInvitablePlaces: vi.fn(),
  getRecommendedSeats: vi.fn(),
  issueInvitations: vi.fn(),
}));

const PATH = { organizerId: 12, eventId: 7 };
const PLAN: FloorPlan = {
  eventId: 7,
  zones: [{ zoneId: 31, kind: "DESIGNATED", name: "R석", color: "#30A46C", basePrice: 30000 }],
  blocks: [
    {
      blockId: 1,
      name: "1층",
      rows: 1,
      columns: 5,
      position: { x: 0, y: 0 },
      angleDegrees: 0,
      seats: [1, 2, 3, 4, 5].map((number) => ({ seatId: 100 + number, row: 1, number, zoneId: 31, attribute: "GENERAL" as const, active: true })),
    },
  ],
};
const SESSIONS = [{ sessionId: 101, date: "2027-03-28", startTime: "19:00" }];
const STAFF_SEATS = [
  { ...SESSIONS[0], excludedSeatIds: [101, 102, 103], invitedSeatIds: [], notExcludableSeatIds: [], quantityZones: [] },
];

function renderForm() {
  renderWithQuery(
    <InvitationIssueForm path={PATH} plan={PLAN} sessions={SESSIONS} staffSeats={STAFF_SEATS} beforeOpen onReset={vi.fn()} />,
  );
}

describe("초대권 발권", () => {
  beforeEach(() => {
    vi.resetAllMocks();
    vi.mocked(getInvitablePlaces).mockResolvedValue({ seatIds: [101, 102, 103], quantityZones: [] });
    vi.mocked(getRecommendedSeats).mockImplementation(async (_, { count }) => ({ seatIds: [101, 102, 103].slice(0, count), rowCount: 1 }));
    vi.mocked(issueInvitations).mockResolvedValue([{ invitationId: 5, recipient: "후원회", ticketCount: 2, link: "https://ticketon.example/i/5" }]);
  });

  it("단체는 추천받은 자리를 한 사람에게 보내고, 판매 대기면 확인을 받은 뒤 발권한다", async () => {
    vi.mocked(issueInvitations).mockRejectedValueOnce(new ApiError("수정 제한이 걸립니다.", 409, "INVITATION_CONFIRMATION_REQUIRED", {}));
    renderForm();

    await userEvent.click(screen.getByRole("radio", { name: /단체 초대/ }));
    await userEvent.type(screen.getByLabelText("받는 사람 / 용도"), "후원회");
    await waitFor(() => expect(screen.getByText("이 회차 관계자석 3석 중 남은 3석")).toBeVisible());
    await userEvent.click(screen.getByRole("button", { name: "한 장 더하기" }));
    expect(await screen.findByText("선택: 1열 1–2번")).toBeVisible();
    await userEvent.click(screen.getByRole("button", { name: "2장 발권" }));

    expect(await screen.findByRole("heading", { name: "초대권을 발권하면 예매가 열린 것과 같은 수정 제한이 걸립니다" })).toBeVisible();
    await userEvent.click(screen.getByRole("button", { name: "발권" }));

    expect(await screen.findByRole("heading", { name: "초대권 2장을 발권했습니다" })).toBeVisible();
    expect(issueInvitations).toHaveBeenLastCalledWith(PATH, {
      kind: "GROUP",
      sessionIds: [101],
      quantityZoneId: null,
      guests: [{ recipient: "후원회", seatIds: [101, 102] }],
      delivery: "COPY_LINK",
      confirmed: true,
    });
  });

  it("개별은 직접 고른 좌석마다 받는 사람을 적고, 모두 연락처가 있어야 문자로 보낸다", async () => {
    renderForm();

    await screen.findByText("선택: 1열 1번");
    await userEvent.click(screen.getByRole("button", { name: "직접 고르기" }));
    await userEvent.click(screen.getByRole("checkbox", { name: "R석 1열 3번" }));
    const [first, second] = screen.getAllByLabelText("받는 사람 / 용도");
    await userEvent.type(first, "기자 A");
    await userEvent.type(second, "기자 B");
    const [firstContact, secondContact] = screen.getAllByLabelText("연락처 (선택)");
    await userEvent.type(firstContact, "010-1234-5678");
    expect(screen.getByRole("button", { name: "문자" })).toBeDisabled();
    await userEvent.type(secondContact, "010-2222-3333");
    await userEvent.click(screen.getByRole("button", { name: "문자" }));
    await userEvent.click(screen.getByRole("button", { name: "2장 발권" }));

    await waitFor(() =>
      expect(issueInvitations).toHaveBeenCalledWith(
        PATH,
        expect.objectContaining({
          kind: "INDIVIDUAL",
          delivery: "SMS",
          guests: [
            { recipient: "기자 A", phoneNumber: "010-1234-5678", seatIds: [101] },
            { recipient: "기자 B", phoneNumber: "010-2222-3333", seatIds: [103] },
          ],
        }),
      ),
    );
  });
});
