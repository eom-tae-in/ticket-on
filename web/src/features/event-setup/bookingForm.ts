import type { BookingSettings, SavedBookingSettings } from "./eventSetupApi";

/** 화면에서 고치는 판매 설정. 숫자 칸은 적는 동안 비거나 잘못될 수 있어 글자로 둔다 */
export type BookingForm = Omit<BookingSettings, "bookingOpensAt" | "maxSeatsPerSelection" | "ticketsPerPersonLimit" | "newPassword"> & {
  newPassword: string;
  /** 2026-09-01T10:00. 비면 판매를 시작하는 순간 연다 */
  opensAt: string;
  maxSeats: string;
  maxTickets: string;
  ticketBasis: "PER_DATE" | "EVENT_TOTAL" | "UNLIMITED";
};

const SEOUL_OFFSET = ":00+09:00";

export function toBookingForm(saved: SavedBookingSettings): BookingForm {
  return {
    visibility: saved.visibility,
    newPassword: "",
    opensAt: saved.bookingOpensAt?.slice(0, 16) ?? "",
    bookingCloseLeadMinutes: saved.bookingCloseLeadMinutes,
    checkinOpenLeadMinutes: saved.checkinOpenLeadMinutes,
    maxSeats: String(saved.maxSeatsPerSelection),
    maxTickets: String(saved.ticketsPerPersonLimit?.maxTickets ?? ""),
    ticketBasis: saved.ticketsPerPersonLimit?.basis ?? "UNLIMITED",
    sessionChoice: saved.sessionChoice,
    reentryAllowed: saved.reentryAllowed,
    minimumAge: saved.minimumAge ?? null,
    cancellationFeeTiers: saved.cancellationFeeTiers,
  };
}

export function toBookingSettings({ newPassword, opensAt, maxSeats, maxTickets, ticketBasis, ...rest }: BookingForm): BookingSettings {
  return {
    ...rest,
    newPassword: rest.visibility === "PASSWORD_PROTECTED" ? newPassword.trim() || null : null,
    bookingOpensAt: opensAt ? opensAt + SEOUL_OFFSET : null,
    maxSeatsPerSelection: Number(maxSeats),
    ticketsPerPersonLimit: ticketBasis === "UNLIMITED" ? undefined : { maxTickets: Number(maxTickets), basis: ticketBasis },
  };
}

/** 60 → 1시간 전, 0 → 시작할 때 */
export function formatLead(minutes: number): string {
  if (minutes === 0) {
    return "시작할 때";
  }
  const [hours, rest] = [Math.floor(minutes / 60), minutes % 60];
  return `${[hours > 0 && `${hours}시간`, rest > 0 && `${rest}분`].filter(Boolean).join(" ")} 전`;
}
