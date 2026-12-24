import { screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { expect, it, vi } from "vitest";
import { renderWithQuery } from "@/shared/test/renderWithQuery";
import { OwnershipClaimForm } from "./OwnershipClaimForm";
import { submitOwnershipClaim } from "./staffApi";

const router = vi.hoisted(() => ({ push: vi.fn() }));
vi.mock("next/navigation", () => ({ useRouter: () => router }));
vi.mock("@/shared/organizer/myProfileApi", async (importOriginal) => ({
  ...(await importOriginal<typeof import("@/shared/organizer/myProfileApi")>()),
  getMyProfile: vi.fn().mockResolvedValue({ staffAccountId: 4, nickname: "푸른바람", avatar: { initial: "푸", paletteIndex: 0 } }),
}));
vi.mock("./staffApi", async (importOriginal) => ({
  ...(await importOriginal<typeof import("./staffApi")>()),
  getStaff: vi.fn().mockResolvedValue({
    members: [{ staffAccountId: 1, nickname: "조용한고래", role: "OWNER", since: "2019-03-01T10:00:00+09:00" }],
    invitations: [],
  }),
  submitOwnershipClaim: vi.fn(),
}));

it("소유자 이전 신청은 마지막으로 연락된 때를 사유 앞에 적어 보낸다", async () => {
  renderWithQuery(<OwnershipClaimForm organizerId={12} />);

  expect(await screen.findByRole("textbox", { name: "지금 소유자" })).toHaveValue("조용한고래");
  await waitFor(() => expect(screen.getByRole("textbox", { name: "새 소유자" })).toHaveValue("푸른바람 (나)"));
  expect(screen.getByRole("button", { name: "신청" })).toBeDisabled();
  await userEvent.type(screen.getByRole("textbox", { name: "마지막으로 연락된 때" }), "2026년 1월");
  await userEvent.type(screen.getByRole("textbox", { name: "사유" }), "전화와 메일에 답이 없습니다");
  await userEvent.click(screen.getByRole("button", { name: "신청" }));

  expect(submitOwnershipClaim).toHaveBeenCalledWith(12, "마지막으로 연락된 때: 2026년 1월\n전화와 메일에 답이 없습니다");
  await waitFor(() => expect(router.push).toHaveBeenCalledWith("/organizer/12/staff"));
});
