import { describe, expect, it } from "vitest";
import type { Invitation, InvitationTicket } from "./invitationApi";
import { contactOf, describeInvitation, describePlaces, describeSessions } from "./invitationText";

const ticket = (label: string, recalled = false): InvitationTicket => ({
  ticketId: 1,
  label,
  status: recalled ? "CANCELLED" : "VALID",
  statusLabel: recalled ? "회수됨" : "유효",
  cancelledAt: recalled ? "2027-03-12T10:00:00+09:00" : null,
});
const INVITATION: Invitation = {
  invitationId: 1,
  kind: "GROUP",
  recipient: "한빛문화재단",
  delivery: "COPY_LINK",
  link: "https://ticketon.example/i/1",
  issuedAt: "2027-03-10T10:00:00+09:00",
  sessions: [],
  tickets: [ticket("R석 1열 4번"), ticket("R석 1열 5번")],
};

describe("초대권 목록의 글", () => {
  it("같은 열에 이어진 자리를 묶는다", () => {
    expect(describePlaces(["R석 1열 4번", "R석 1열 5번", "R석 2열 4번", "R석 2열 5번"])).toBe("R석 1열 4–5번, 2열 4–5번");
    expect(describePlaces(["R석 1층 1열 1번", "S석 2층 1열 1번"])).toBe("R석 1층 1열 1번, S석 2층 1열 1번");
  });

  it("열이 많으면 나머지는 수만 적는다", () => {
    expect(describePlaces(["R석 1열 1번", "R석 2열 1번", "R석 3열 1번", "R석 3열 2번"])).toBe("R석 1열 1번, 2열 1번 외 2석");
  });

  it("좌석이 없는 구역은 장수를 적는다", () => {
    expect(describePlaces(["스탠딩A · 0091-1", "스탠딩A · 0091-2"])).toBe("스탠딩A 2장");
  });

  it("여러 날이면 첫날과 마지막 날을 적는다", () => {
    const session = (date: string) => ({ sessionId: 1, date, cancelled: false });
    expect(describeSessions([session("2027-05-03"), session("2027-05-04"), session("2027-05-05")])).toBe("5/3 (월) – 5/5 (수) · 3일");
  });

  it("모두 회수했으면 회수한 날을, 일부면 회수한 수를 적는다", () => {
    expect(describeInvitation({ ...INVITATION, tickets: [ticket("R석 2열 5번", true)] })).toBe("회수 3/12 · 좌석 잠금 풀림");
    expect(describeInvitation({ ...INVITATION, tickets: [ticket("R석 1열 4번"), ticket("R석 1열 5번", true)] })).toBe(
      "담당자 1명에게 링크 1개 · 회수 1",
    );
  });

  it("연락처 한 칸에서 이메일과 전화번호를 가른다", () => {
    expect(contactOf(" press@example.com ")).toEqual({ email: "press@example.com" });
    expect(contactOf("010-1234-5678")).toEqual({ phoneNumber: "010-1234-5678" });
    expect(contactOf(" ")).toEqual({});
  });
});
