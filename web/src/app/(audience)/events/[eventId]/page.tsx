import type { Metadata } from "next";
import { Suspense } from "react";
import { EventPage, eventMetadata } from "@/features/event/EventPage";
import { Loading } from "@/shared/layout/QueryView";
import { singleValue } from "@/shared/navigation/searchParams";

type Props = PageProps<"/events/[eventId]">;

export async function generateMetadata(props: Props): Promise<Metadata> {
  return eventMetadata(await addressOf(props));
}

/** 행사 상세. 주소의 eventId는 추측할 수 없는 공개 주소다 */
export default function Page(props: Props) {
  return (
    <Suspense fallback={<Loading />}>
      {addressOf(props).then((address) => (
        <EventPage {...address} />
      ))}
    </Suspense>
  );
}

async function addressOf({ params, searchParams }: Props) {
  const [{ eventId }, { preview }] = await Promise.all([params, searchParams]);
  return { publicAddress: eventId, previewToken: singleValue(preview) };
}
