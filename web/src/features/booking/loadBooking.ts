import { notFound, redirect } from "next/navigation";
import { ApiError } from "@/shared/api/ApiError";
import { loginPageOf } from "@/shared/api/area";
import { call } from "@/shared/api/client";
import type { components } from "@/shared/api/schema";
import { serverApi } from "@/shared/api/serverApi";
import { eventBookingHref, eventPageHref } from "@/shared/event/eventPages";
import { loadEvent, type PublicEvent } from "@/shared/event/loadEvent";
import { bookingChangeHref } from "@/shared/navigation/bookingPages";
import { bookingTargetOf, type BookingTarget } from "./bookingTarget";

/**
 * 예매 화면을 열기 전에 확인한다. 로그인하지 않았으면 로그인하고 이 주소로 돌아온다.
 * 열 수 없거나 지금 예매를 받지 않는 행사면 까닭이 적힌 행사 상세로 보낸다.
 *
 * @param path 로그인하고 돌아올 주소
 */
export async function loadBookableEvent(publicAddress: string, path: string): Promise<PublicEvent> {
  if (!(await isLoggedIn())) {
    redirect(loginPageOf("audience", path));
  }
  const { event } = await loadEvent(publicAddress);
  if (event?.status !== "ON_SALE") {
    redirect(eventPageHref(publicAddress));
  }
  return event;
}

/** 회차를 고른 다음 화면. 주소의 회차가 이 행사의 것이 아니면 회차 선택으로 보낸다 */
export async function loadBookingStep(
  publicAddress: string,
  step: string,
  values: Record<string, string | string[] | undefined>,
): Promise<{ event: PublicEvent; target: BookingTarget }> {
  const event = await loadBookableEvent(publicAddress, `${eventBookingHref(publicAddress)}/${step}?${queryOf(values)}`);
  const target = bookingTargetOf(event, values);
  if (!target) {
    redirect(eventBookingHref(publicAddress));
  }
  return { event, target };
}

export type BookingChangeForm = components["schemas"]["BookingChangeFormResponse"];

/**
 * 좌석 · 회차 변경 화면. 주소에 바꿀 티켓과 새 회차가 있으면 target이 함께 온다.
 * 로그인하지 않았으면 로그인하고 돌아온다. 행사를 열 수 없으면 까닭이 적힌 행사 상세로 보낸다.
 */
export async function loadBookingChange(
  bookingId: string,
  values: Record<string, string | string[] | undefined>,
): Promise<{ form: BookingChangeForm; event: PublicEvent; target?: BookingTarget }> {
  const form = await loadBookingChangeForm(bookingId, values);
  const { event } = await loadEvent(form.publicAddress);
  if (!event) {
    redirect(eventPageHref(form.publicAddress));
  }
  return { form, event, target: values.sessions ? bookingTargetOf(event, { ...values, change: bookingId }) : undefined };
}

async function loadBookingChangeForm(bookingId: string, values: Record<string, string | string[] | undefined>): Promise<BookingChangeForm> {
  try {
    return await call(
      (await serverApi()).GET("/api/audience/bookings/{bookingId}/change", { params: { path: { bookingId: Number(bookingId) } } }),
      { loginOptional: true },
    );
  } catch (error) {
    if (error instanceof ApiError && error.status === 401) {
      redirect(loginPageOf("audience", `${bookingChangeHref(Number(bookingId))}?${queryOf(values)}`));
    }
    if (error instanceof ApiError && error.status === 404) {
      notFound();
    }
    throw error;
  }
}

function queryOf(values: Record<string, string | string[] | undefined>): URLSearchParams {
  return new URLSearchParams(Object.entries(values).flatMap(([name, value]) => (typeof value === "string" ? [[name, value]] : [])));
}

async function isLoggedIn(): Promise<boolean> {
  try {
    await call((await serverApi()).GET("/api/audience/account"), { loginOptional: true });
    return true;
  } catch (error) {
    if (error instanceof ApiError && error.status === 401) {
      return false;
    }
    throw error;
  }
}
