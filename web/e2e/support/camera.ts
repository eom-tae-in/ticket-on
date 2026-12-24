import type { Page } from "@playwright/test";
import QRCode from "qrcode";

const SIZE = 480;

/** 카메라 대신 그림판을 비춘다. 그 화면을 열기 전에 부른다 */
export async function useFakeCamera(page: Page): Promise<void> {
  await page.addInitScript((size) => {
    const canvas = document.createElement("canvas");
    canvas.width = canvas.height = size;
    const context = canvas.getContext("2d")!;
    const held = new Image();
    let frame = 0;
    // 손에 든 휴대폰처럼 장마다 크기와 기울기를 조금씩 바꾼다. 멈춘 그림은 읽는 라이브러리가 한 번 놓치면 끝까지 놓친다
    setInterval(() => {
      frame += 1;
      context.fillStyle = "white";
      context.fillRect(0, 0, size, size);
      if (held.complete && held.naturalWidth > 0) {
        const side = size * (0.5 + 0.1 * Math.sin(frame));
        context.save();
        context.translate(size / 2, size / 2);
        context.rotate(0.05 * Math.sin(frame * 0.7));
        context.drawImage(held, -side / 2, -side / 2, side, side);
        context.restore();
      }
    }, 100);
    navigator.mediaDevices.getUserMedia = async () => canvas.captureStream(10);
    window.addEventListener("hold-up", (event) => (held.src = (event as CustomEvent<string>).detail));
  }, SIZE);
}

/** QR을 카메라 앞에 댄다 */
export async function holdUpToCamera(page: Page, text: string): Promise<void> {
  const picture = await QRCode.toDataURL(text, { width: SIZE / 2 });
  await page.evaluate((detail) => window.dispatchEvent(new CustomEvent("hold-up", { detail })), picture);
}
