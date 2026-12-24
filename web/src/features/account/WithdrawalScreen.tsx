"use client";

import { useQuery } from "@tanstack/react-query";
import { CircleCheck, TriangleAlert } from "lucide-react";
import { useState } from "react";
import { BottomAction, NarrowPage } from "@/shared/layout/NarrowPage";
import { QueryView } from "@/shared/layout/QueryView";
import { useAction } from "@/shared/lib/useAction";
import { MY_TICKETS_HREF } from "@/shared/navigation/bookingPages";
import { MY_HREF } from "@/shared/navigation/myPages";
import { sessionsText } from "@/shared/ticket/ticketSessions";
import { Button, ButtonLink } from "@/shared/ui/Button";
import { Dialog } from "@/shared/ui/Dialog";
import { EmptyState } from "@/shared/ui/EmptyState";
import { getWithdrawalCheck, withdraw, type UpcomingCard } from "./myAccountApi";

/** 회원 탈퇴. 공연 전 티켓이 있으면 까닭과 그 예매를 보인다 */
export function WithdrawalScreen() {
  const [withdrawn, setWithdrawn] = useState(false);
  // 탈퇴한 뒤 다시 부르면 로그인 화면으로 밀려난다
  const query = useQuery({ queryKey: ["withdrawal"], queryFn: getWithdrawalCheck, enabled: !withdrawn });

  if (withdrawn) {
    return (
      <NarrowPage backHref="/">
        <div className="my-auto">
          <EmptyState
            icon={CircleCheck}
            title="탈퇴했습니다"
            description="개인정보를 지우고 모든 기기에서 로그아웃했습니다."
            action={
              // 앞 화면에 남은 내 정보를 버리도록 새로 연다
              <Button variant="secondary" size="medium" onClick={() => window.location.replace("/")}>
                홈으로
              </Button>
            }
          />
        </div>
      </NarrowPage>
    );
  }
  return (
    <NarrowPage title="회원 탈퇴" backHref={MY_HREF}>
      <QueryView query={query}>
        {({ ticketCount, cards }) =>
          ticketCount > 0 ? <Blocked ticketCount={ticketCount} cards={cards} /> : <Confirm onWithdrawn={() => setWithdrawn(true)} />
        }
      </QueryView>
    </NarrowPage>
  );
}

function Blocked({ ticketCount, cards }: { ticketCount: number; cards: UpcomingCard[] }) {
  return (
    <div className="my-auto">
      <EmptyState
        icon={TriangleAlert}
        title={`공연 전 티켓이 ${ticketCount}장 있습니다`}
        description="티켓을 취소하거나, 공연이 끝난 뒤 탈퇴할 수 있습니다."
        action={
          <ButtonLink href={MY_TICKETS_HREF} variant="secondary" size="medium">
            내 티켓 보기
          </ButtonLink>
        }
      />
      <ul className="flex list-disc flex-col gap-2xs px-xl text-body-small text-text-secondary">
        {cards.map((card) => (
          <li key={card.publicAddress}>
            {card.eventTitle} {sessionsText(card.sessions)} · {card.validTicketCount}장
          </li>
        ))}
      </ul>
    </div>
  );
}

function Confirm({ onWithdrawn }: { onWithdrawn: () => void }) {
  const [asking, setAsking] = useState(false);
  const { run, pending } = useAction(async () => {
    await withdraw();
    onWithdrawn();
  });

  return (
    <>
      <h2 className="pt-lg text-heading-small text-text-primary">탈퇴하면 이렇게 됩니다</h2>
      <ul className="flex list-disc flex-col gap-sm py-md ps-lg text-body-medium text-text-secondary">
        <li>이름, 생년월일, 이메일, 휴대폰 번호를 바로 지웁니다. 되돌릴 수 없습니다.</li>
        <li>지난 예매와 결제 내역, 받은 알림을 다시 볼 수 없습니다. 필요하면 먼저 저장해 두세요.</li>
        <li>오픈 알림 신청과 카카오·구글 연결도 사라집니다.</li>
        <li>법에 따라 결제 기록은 5년 동안 보관하지만, 누구의 것인지는 남기지 않습니다.</li>
        <li>같은 이메일과 휴대폰 번호로 다시 가입할 수 있습니다. 이용이 정지된 계정이면 그 번호로는 가입할 수 없습니다.</li>
      </ul>
      <BottomAction>
        <Button variant="danger" fullWidth onClick={() => setAsking(true)}>
          탈퇴하기
        </Button>
      </BottomAction>
      <Dialog
        open={asking}
        title="정말 탈퇴할까요?"
        onClose={() => setAsking(false)}
        actions={
          <>
            <Button variant="secondary" size="medium" onClick={() => setAsking(false)}>
              취소
            </Button>
            <Button variant="danger" size="medium" pending={pending} onClick={run}>
              탈퇴하기
            </Button>
          </>
        }
      >
        지운 정보는 되살릴 수 없습니다.
      </Dialog>
    </>
  );
}
