/** 가입이 막힌 까닭을 그 칸 아래에 보인다 — 서버의 오류 코드 → 칸 이름 */
export const FIELD_OF_SIGN_UP_ERROR = {
  PHONE_NUMBER_ALREADY_REGISTERED: "phoneNumber",
  AUDIENCE_EMAIL_ALREADY_REGISTERED: "email",
  AUDIENCE_UNDER_MINIMUM_AGE: "birthDate",
  STAFF_EMAIL_ALREADY_REGISTERED: "email",
  STAFF_NICKNAME_ALREADY_TAKEN: "nickname",
  RANDOM_NICKNAME_EXHAUSTED: "nickname",
};
