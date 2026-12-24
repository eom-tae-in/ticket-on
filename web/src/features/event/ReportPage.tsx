import { redirect } from "next/navigation";
import { loginPageOf } from "@/shared/api/area";
import { isAudienceLoggedIn } from "@/shared/api/isAudienceLoggedIn";
import { eventPageHref, eventReportHref } from "@/shared/event/eventPages";
import { loadEvent } from "@/shared/event/loadEvent";
import { ReportScreen } from "./ReportScreen";

/** 신고 화면을 열기 전에 확인한다. 로그인하지 않았으면 로그인하고 돌아오고, 열 수 없는 행사면 까닭이 적힌 행사 상세로 보낸다 */
export async function ReportPage({ publicAddress }: { publicAddress: string }) {
  if (!(await isAudienceLoggedIn())) {
    redirect(loginPageOf("audience", eventReportHref(publicAddress)));
  }
  const { event } = await loadEvent(publicAddress);
  if (!event) {
    redirect(eventPageHref(publicAddress));
  }
  return <ReportScreen publicAddress={publicAddress} eventTitle={event.title} />;
}
