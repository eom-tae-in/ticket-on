import { withScheme } from "@/shared/lib/links";
import type { BasicInformation, EventCategories, EventType, EventWizard } from "./eventSetupApi";

export const EMPTY_INFORMATION: BasicInformation = {
  title: "",
  type: "PERFORMANCE",
  categoryName: "",
  genreName: "",
  introduction: "",
  venueName: "",
  venueAddress: "",
  venueDetails: "",
  mapLink: "",
  publicContact: "",
};

export function toBasicForm(wizard: EventWizard | undefined): BasicInformation {
  return { ...EMPTY_INFORMATION, ...wizard?.basicInformation };
}

export function toBasicInformation(form: BasicInformation): BasicInformation {
  return { ...form, mapLink: form.mapLink?.trim() ? withScheme(form.mapLink.trim()) : null };
}

/** '기타'를 골랐으면 장르명을 따로 적는다 */
export function isOtherCategory({ categoryName }: BasicInformation, categories: EventCategories | undefined): boolean {
  return categoryName !== "" && categoryName === categories?.otherCategoryName;
}

/** 그 유형에서 고를 수 있는 카테고리 */
export function categoryNamesOf(chosen: EventType, categories: EventCategories | undefined): string[] {
  return categories ? [...(categories.types.find(({ type }) => type === chosen)?.categoryNames ?? []), categories.otherCategoryName] : [];
}
