import { useSyncExternalStore } from "react";

const STORAGE_KEY = "ticket-on.checkin.sound";
const CHANGED = "ticket-on.checkin.sound-changed";

/** 결과 소리를 낼지 — 처음에는 켜져 있고 이 기기에만 적용된다 */
export function useSoundSetting(): [boolean, (on: boolean) => void] {
  const soundOn = useSyncExternalStore(subscribe, isSoundOn, () => true);
  return [soundOn, saveSound];
}

function isSoundOn(): boolean {
  return localStorage.getItem(STORAGE_KEY) !== "off";
}

function saveSound(on: boolean): void {
  localStorage.setItem(STORAGE_KEY, on ? "on" : "off");
  window.dispatchEvent(new Event(CHANGED));
}

function subscribe(onChange: () => void): () => void {
  window.addEventListener(CHANGED, onChange);
  window.addEventListener("storage", onChange);
  return () => {
    window.removeEventListener(CHANGED, onChange);
    window.removeEventListener("storage", onChange);
  };
}
