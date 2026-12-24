const FIRST_SYLLABLE = "가".charCodeAt(0);
const LAST_SYLLABLE = "힣".charCodeAt(0);
const FINAL_CONSONANTS = 28;

/** 받침에 맞춘 을 · 를. 한글로 끝나지 않으면 "를" */
export function withObjectParticle(word: string): string {
  const last = word.charCodeAt(word.length - 1);
  const endsWithConsonant = last >= FIRST_SYLLABLE && last <= LAST_SYLLABLE && (last - FIRST_SYLLABLE) % FINAL_CONSONANTS > 0;
  return `${word}${endsWithConsonant ? "을" : "를"}`;
}
