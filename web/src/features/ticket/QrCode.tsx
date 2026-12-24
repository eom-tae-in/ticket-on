import { create } from "qrcode";

/** 스캐너가 QR의 가장자리를 찾으려면 둘레가 비어 있어야 한다. 규격이 정한 네 칸 */
const QUIET_ZONE = 4;

/** QR 열쇠를 QR로 그린다. 화면 색을 따르지 않고 늘 흰 바탕에 검정이다 — 뒤집힌 QR은 못 읽는 스캐너가 있다 */
export function QrCode({ value, label }: { value: string; label: string }) {
  const { size, data } = create(value, { errorCorrectionLevel: "M" }).modules;
  const path = Array.from(data, (dark, index) =>
    dark ? `M${(index % size) + QUIET_ZONE} ${Math.floor(index / size) + QUIET_ZONE}h1v1h-1z` : "",
  ).join("");
  const length = size + QUIET_ZONE * 2;

  return (
    <svg role="img" aria-label={label} viewBox={`0 0 ${length} ${length}`} shapeRendering="crispEdges" className="aspect-square w-full max-w-[240px]">
      <rect width={length} height={length} fill="#fff" />
      <path d={path} fill="#000" />
    </svg>
  );
}
