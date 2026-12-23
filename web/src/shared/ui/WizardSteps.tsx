import { Check } from "lucide-react";
import { Fragment } from "react";
import { classNames } from "@/shared/lib/classNames";

export type WizardStepItem = {
  label: string;
  state: "done" | "current" | "upcoming";
  /** 누르면 그 단계로 간다. 아직 갈 수 없으면 넣지 않는다 */
  onSelect?: () => void;
};

/** Figma Wizard Steps — 여러 단계 가운데 지금 어디인지 */
export function WizardSteps({ label, steps }: { label: string; steps: readonly WizardStepItem[] }) {
  return (
    <nav aria-label={label} className="overflow-x-auto">
      <ol className="mx-auto flex w-max items-center gap-xs px-md py-xs">
        {steps.map((step, index) => (
          <Fragment key={step.label}>
            {index > 0 && (
              <li
                aria-hidden
                className={classNames("h-[2px] w-md rounded-full", step.state === "upcoming" ? "bg-bg-muted" : "bg-bg-brand")}
              />
            )}
            <li>
              <StepButton step={step} number={index + 1} />
            </li>
          </Fragment>
        ))}
      </ol>
    </nav>
  );
}

function StepButton({ step: { label, state, onSelect }, number }: { step: WizardStepItem; number: number }) {
  return (
    <button
      type="button"
      disabled={!onSelect}
      aria-current={state === "current" ? "step" : undefined}
      onClick={onSelect}
      className="flex h-control-md items-center gap-xs rounded-md px-2xs whitespace-nowrap enabled:cursor-pointer enabled:hover:bg-bg-subtle"
    >
      <span
        className={classNames(
          "flex size-icon-lg items-center justify-center rounded-full text-label-small",
          state === "upcoming" ? "bg-bg-subtle text-text-tertiary" : "bg-bg-brand text-text-on-brand",
        )}
      >
        {state === "done" ? <Check role="img" aria-label="마침" className="size-icon-sm" /> : number}
      </span>
      <span
        className={classNames(
          state === "current" ? "text-label-medium text-text-primary" : "text-body-medium",
          state === "done" && "text-text-primary",
          state === "upcoming" && "text-text-tertiary",
        )}
      >
        {label}
      </span>
    </button>
  );
}
