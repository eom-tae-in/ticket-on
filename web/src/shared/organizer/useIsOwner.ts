"use client";

import { useQuery } from "@tanstack/react-query";
import { getOrganizerHome, ORGANIZER_HOME_KEY } from "./organizerHomeApi";

/** 내가 그 주최자의 소유자인지. 소유자만 하는 일의 버튼은 운영자에게 보이지 않는다 */
export function useIsOwner(organizerId: number): boolean {
  const home = useQuery({ queryKey: ORGANIZER_HOME_KEY, queryFn: getOrganizerHome });
  return home.data?.affiliations.some((affiliation) => affiliation.organizerId === organizerId && affiliation.role === "OWNER") ?? false;
}
