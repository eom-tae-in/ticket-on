/** 자르는 창에서 본 그림의 자리. 창의 크기를 1로 본 비율이라 화면 크기와 상관없다 */
export type CropView = {
  /** 1이면 그림이 창을 빈틈없이 덮는 가장 작은 크기 */
  zoom: number;
  /** 그림 가운데가 창 가운데에서 벗어난 만큼 — 창 너비·높이의 비율 */
  offsetX: number;
  offsetY: number;
};

export const POSTER_RATIO = 3 / 4;
export const MAX_ZOOM = 4;
export const WHOLE_VIEW: CropView = { zoom: 1, offsetX: 0, offsetY: 0 };

/** 창의 너비와 높이를 1로 본 그림의 크기 */
export function scaledSize({ width, height }: { width: number; height: number }, zoom: number) {
  const ratio = width / height;
  return ratio > POSTER_RATIO ? { width: (ratio / POSTER_RATIO) * zoom, height: zoom } : { width: zoom, height: (POSTER_RATIO / ratio) * zoom };
}

/** 창 안에 빈 곳이 생기지 않게 자리를 되돌린다 */
export function keepCovered(view: CropView, image: { width: number; height: number }): CropView {
  const zoom = Math.min(Math.max(view.zoom, 1), MAX_ZOOM);
  const size = scaledSize(image, zoom);
  const limit = (offset: number, length: number) => Math.min(Math.max(offset, (1 - length) / 2), (length - 1) / 2);
  return { zoom, offsetX: limit(view.offsetX, size.width), offsetY: limit(view.offsetY, size.height) };
}

/** 원래 그림에서 잘라 낼 네모(픽셀) */
export function cropArea(view: CropView, image: { width: number; height: number }) {
  const size = scaledSize(image, view.zoom);
  return {
    x: ((size.width - 1) / 2 - view.offsetX) * (image.width / size.width),
    y: ((size.height - 1) / 2 - view.offsetY) * (image.height / size.height),
    width: image.width / size.width,
    height: image.height / size.height,
  };
}
