import type { Metadata } from "next";
import { EventDetail } from "./EventDetail";
import { MY_TICKETS_HREF } from "@/shared/navigation/bookingPages";
import { ButtonLink } from "@/shared/ui/Button";
import { EventPasswordForm } from "./EventPasswordForm";
import { loadEvent } from "@/shared/event/loadEvent";
import { PageUnavailable } from "@/shared/layout/PageUnavailable";

type EventPageProps = { publicAddress: string; previewToken?: string };

const DESCRIPTION_LENGTH = 100;

/** 카톡 같은 곳의 링크 미리보기 — 제목과 포스터, 소개의 앞부분. 암호가 걸렸으면 행사의 내용을 싣지 않는다 */
export async function eventMetadata({ publicAddress, previewToken }: EventPageProps): Promise<Metadata> {
  const { event, refusal } = await loadEvent(publicAddress, previewToken);
  if (refusal) {
    return { title: refusal.message, robots: { index: false } };
  }
  const introduction = event.introduction.replace(/\s+/g, " ").trim();
  const description = introduction.length > DESCRIPTION_LENGTH ? `${introduction.slice(0, DESCRIPTION_LENGTH)}…` : introduction;
  return {
    title: event.title,
    description,
    openGraph: {
      type: "website",
      siteName: "ticket-on",
      title: event.title,
      description,
      images: event.posterUrl ? [event.posterUrl] : [],
    },
    robots: event.preview ? { index: false } : undefined,
  };
}

/** 행사 상세의 주소를 열었을 때 — 행사, 암호 입력, 열 수 없는 까닭 가운데 하나 */
export async function EventPage({ publicAddress, previewToken }: EventPageProps) {
  const { event, refusal } = await loadEvent(publicAddress, previewToken);
  if (event) {
    return <EventDetail event={event} />;
  }
  if (refusal.code === "EVENT_PASSWORD_NEEDED") {
    return <EventPasswordForm publicAddress={publicAddress} message={refusal.message} />;
  }
  if (refusal.code === "EVENT_PAGE_TAKEN_DOWN") {
    return (
      <PageUnavailable
        title="행사 상세"
        message={refusal.message}
        description="이 행사를 예매하셨다면 표는 그대로 유효합니다."
        action={
          <ButtonLink href={MY_TICKETS_HREF} variant="secondary" size="medium">
            내 티켓 보기
          </ButtonLink>
        }
      />
    );
  }
  return <PageUnavailable title="행사 상세" message={refusal.message} />;
}
