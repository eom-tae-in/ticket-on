import type { Locator } from "@playwright/test";
import { BinaryBitmap, DecodeHintType, HybridBinarizer, QRCodeReader, RGBLuminanceSource } from "@zxing/library";

/** 곧고 깨끗한 그림이라고 알린다. 사진에서 찾듯 읽으면 멀쩡한 QR도 스무 장에 한 장쯤 놓친다 */
const DRAWN_NOT_PHOTOGRAPHED = new Map([[DecodeHintType.PURE_BARCODE, true]]);

/** 화면에 그려진 QR을 읽는다 */
export async function readQr(qr: Locator): Promise<string> {
  const { luminances, size } = await qr.evaluate(async (svg) => {
    const size = 400;
    const image = new Image(size, size);
    image.src = `data:image/svg+xml,${encodeURIComponent(new XMLSerializer().serializeToString(svg))}`;
    await image.decode();
    const canvas = document.createElement("canvas");
    canvas.width = canvas.height = size;
    const context = canvas.getContext("2d")!;
    context.drawImage(image, 0, 0, size, size);
    const pixels = context.getImageData(0, 0, size, size).data;
    return { size, luminances: Array.from({ length: size * size }, (_, index) => pixels[index * 4]) };
  });
  const source = new RGBLuminanceSource(Uint8ClampedArray.from(luminances), size, size);
  return new QRCodeReader().decode(new BinaryBitmap(new HybridBinarizer(source)), DRAWN_NOT_PHOTOGRAPHED).getText();
}
