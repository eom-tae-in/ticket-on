import { screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/shared/api/ApiError";
import { cancelOpenAlert, getOpenAlerts, requestOpenAlert } from "@/shared/event/openAlertApi";
import { renderWithQuery } from "@/shared/test/renderWithQuery";
import { changeMarketingConsent, changePreference, getNotificationSettings, openInbox, type NotificationSettings } from "./notificationApi";
import { NotificationInbox } from "./NotificationInbox";
import { NotificationSettingsScreen } from "./NotificationSettingsScreen";
import { OpenAlertsScreen } from "./OpenAlertsScreen";

vi.mock("next/navigation", () => ({ usePathname: () => "/my/notifications", useRouter: () => ({}) }));
vi.mock("./notificationApi", async (original) => ({
  ...(await original<typeof import("./notificationApi")>()),
  openInbox: vi.fn(),
  getNotificationSettings: vi.fn(),
  changePreference: vi.fn(),
  changeMarketingConsent: vi.fn(),
}));
vi.mock("@/shared/event/openAlertApi", async (original) => ({
  ...(await original<typeof import("@/shared/event/openAlertApi")>()),
  getOpenAlerts: vi.fn(),
  requestOpenAlert: vi.fn(),
  cancelOpenAlert: vi.fn(),
}));

beforeEach(() => vi.resetAllMocks());

describe("알림함", () => {
  it("새로 온 것만 새 알림으로 알리고, 글 속의 주소는 누를 수 있다", async () => {
    vi.mocked(openInbox).mockResolvedValue([
      { id: 2, title: "예매가 열렸습니다", body: "예매하기: https://ticket-on.example/events/abc\n", sentAt: "2025-03-10T10:00:00+09:00", isNew: true },
      { id: 1, title: "예매 완료", body: "R석 2장", sentAt: "2025-03-01T10:00:00+09:00", isNew: false },
    ]);
    renderWithQuery(<NotificationInbox />);

    expect(await screen.findByRole("heading", { name: "새 알림: 예매가 열렸습니다 · 2025.3.10" })).toBeVisible();
    expect(screen.getByRole("heading", { name: "예매 완료 · 2025.3.1" })).toBeVisible();
    expect(screen.getByRole("link", { name: /events\/abc/ })).toHaveAttribute("href", "https://ticket-on.example/events/abc");
    expect(screen.getByRole("link", { name: "알림" })).toHaveAttribute("aria-current", "page");
  });

  it("받은 것이 없으면 그렇다고 알린다", async () => {
    vi.mocked(openInbox).mockResolvedValue([]);
    renderWithQuery(<NotificationInbox />);

    expect(await screen.findByText("받은 알림이 없습니다")).toBeVisible();
  });
});

describe("알림 설정", () => {
  const settings = (changed: Partial<NotificationSettings> = {}): NotificationSettings => ({
    preferences: [
      { preference: "BOOKING_CONFIRMATION", receives: true },
      { preference: "DAY_BEFORE_REMINDER", receives: true },
      { preference: "BOOKING_OPEN", receives: true },
    ],
    marketing: { agreed: false, agreedAt: null, withdrawnAt: "2025-03-12T10:00:00+09:00" },
    ...changed,
  });

  it("끄면 바로 꺼지고, 저장하지 못하면 까닭을 알리고 되돌아간다", async () => {
    vi.mocked(getNotificationSettings).mockResolvedValue(settings());
    vi.mocked(changePreference).mockRejectedValue(new ApiError("잠시 뒤 다시 시도해 주세요.", 500, "", {}));
    renderWithQuery(<NotificationSettingsScreen />);

    await userEvent.click(await screen.findByRole("switch", { name: "공연 전날 안내" }));

    expect(changePreference).toHaveBeenCalledWith("DAY_BEFORE_REMINDER", false);
    expect(await screen.findByText("잠시 뒤 다시 시도해 주세요.")).toBeVisible();
    await waitFor(() => expect(screen.getByRole("switch", { name: "공연 전날 안내" })).toBeChecked());
  });

  it("마케팅 수신은 언제 철회하고 동의했는지 함께 보인다", async () => {
    vi.mocked(getNotificationSettings)
      .mockResolvedValueOnce(settings())
      .mockResolvedValue(settings({ marketing: { agreed: true, agreedAt: "2025-04-01T10:00:00+09:00", withdrawnAt: null } }));
    renderWithQuery(<NotificationSettingsScreen />);

    expect(await screen.findByText("2025.3.12 철회 · 다시 켜면 동의 일시가 새로 기록됩니다")).toBeVisible();
    await userEvent.click(screen.getByRole("switch", { name: "신규 행사 소식" }));

    expect(vi.mocked(changeMarketingConsent).mock.calls[0][0]).toBe(true);
    expect(await screen.findByText("2025.4.1 동의 · 언제든 철회할 수 있습니다")).toBeVisible();
  });
});

describe("오픈 알림을 신청한 행사", () => {
  const events = [{ publicAddress: "abc", title: "여름의 끝", bookingOpensAt: "2026-03-01T10:00:00+09:00" }];

  it("끈 줄은 남아 있어 다시 켤 수 있다", async () => {
    vi.mocked(getOpenAlerts).mockResolvedValue({ events, receiving: true });
    renderWithQuery(<OpenAlertsScreen />);

    expect(await screen.findByText("3월 1일 (일) 10:00 예매 오픈")).toBeVisible();
    const alert = screen.getByRole("switch", { name: "여름의 끝 오픈 알림" });
    await userEvent.click(alert);
    expect(cancelOpenAlert).toHaveBeenCalledWith("abc");
    await waitFor(() => expect(alert).not.toBeChecked());

    await userEvent.click(alert);
    expect(requestOpenAlert).toHaveBeenCalledWith("abc");
    await waitFor(() => expect(alert).toBeChecked());
  });

  it("알림 설정이 꺼져 있으면 설정으로 안내한다", async () => {
    vi.mocked(getOpenAlerts).mockResolvedValue({ events, receiving: false });
    renderWithQuery(<OpenAlertsScreen />);

    expect(await screen.findByRole("link", { name: "알림 설정 열기" })).toHaveAttribute("href", "/my/notification-settings");
  });
});
