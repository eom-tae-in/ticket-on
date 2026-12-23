/** Figma Progress Bar — 전체 가운데 얼마나 했는지 */
export function ProgressBar({ label, value, max }: { label: string; value: number; max: number }) {
  return (
    <div
      role="progressbar"
      aria-label={label}
      aria-valuenow={value}
      aria-valuemin={0}
      aria-valuemax={max}
      className="h-xs w-full overflow-hidden rounded-full bg-bg-muted"
    >
      <div className="h-full rounded-full bg-bg-brand" style={{ width: `${(value / max) * 100}%` }} />
    </div>
  );
}
