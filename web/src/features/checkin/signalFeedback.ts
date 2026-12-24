import type { EntryJudgement } from "./checkinApi";

type Signal = EntryJudgement["signal"];
type Tone = { frequency: number; seconds: number; shape: OscillatorType };

/** 화면을 보지 않아도 갈리게 높이와 횟수를 다르게 한다 — 통과는 높게 한 번, 경고는 두 번, 차단은 낮고 길게 */
const TONES: Record<Signal, Tone[]> = {
  PASS: [{ frequency: 1320, seconds: 0.12, shape: "sine" }],
  WARNING: [
    { frequency: 660, seconds: 0.14, shape: "triangle" },
    { frequency: 660, seconds: 0.14, shape: "triangle" },
  ],
  BLOCK: [{ frequency: 196, seconds: 0.55, shape: "square" }],
};
const GAP_SECONDS = 0.09;
const VOLUME = 0.35;

/** 진동 길이(밀리초). 아이폰 웹 브라우저에는 진동이 없다 */
const VIBRATIONS: Record<Signal, number[]> = { PASS: [80], WARNING: [90, 70, 90], BLOCK: [450] };

let audio: AudioContext | undefined;

/** 소리를 낼 수 있게 한다. 브라우저는 누른 순간에만 허락하므로 버튼을 눌렀을 때 부른다 */
export function unlockSound(): void {
  if (typeof AudioContext === "undefined") {
    return;
  }
  audio ??= new AudioContext();
  if (audio.state === "suspended") {
    void audio.resume();
  }
}

/** 결과를 소리와 진동으로도 알린다 */
export function playSignal(signal: Signal, soundOn: boolean): void {
  navigator.vibrate?.(VIBRATIONS[signal]);
  if (!soundOn) {
    return;
  }
  unlockSound();
  if (!audio) {
    return;
  }
  let startsAt = audio.currentTime;
  for (const { frequency, seconds, shape } of TONES[signal]) {
    const oscillator = audio.createOscillator();
    const volume = audio.createGain();
    oscillator.type = shape;
    oscillator.frequency.value = frequency;
    volume.gain.setValueAtTime(VOLUME, startsAt);
    volume.gain.setTargetAtTime(0, startsAt + seconds - 0.03, 0.01);
    oscillator.connect(volume).connect(audio.destination);
    oscillator.start(startsAt);
    oscillator.stop(startsAt + seconds + 0.03);
    startsAt += seconds + GAP_SECONDS;
  }
}
