"use client";

import { useQuery } from "@tanstack/react-query";
import { Eraser, LayoutGrid, Plus, RotateCw, Trash2, ZoomIn, ZoomOut } from "lucide-react";
import { useState, type ReactNode } from "react";
import { QueryView } from "@/shared/layout/QueryView";
import { textOf } from "@/shared/lib/fieldValues";
import { blockBounds, mapBounds, SEAT_PITCH, type BlockPlacement } from "@/shared/seatmap/geometry";
import { Button } from "@/shared/ui/Button";
import { Dialog } from "@/shared/ui/Dialog";
import { IconButton } from "@/shared/ui/IconButton";
import { TextField } from "@/shared/ui/TextField";
import { ZoneLegendItem } from "@/shared/ui/ZoneLegendItem";
import { BlockPanel } from "./BlockPanel";
import type { StepProps } from "./EventSetup";
import {
  activateSeats,
  addSeatBlock,
  addZone,
  applySeatingTemplate,
  assignSeats,
  changeSeatAttribute,
  changeSeatExclusion,
  changeZone,
  eventPartKey,
  getFloorPlan,
  getStaffSeats,
  moveSeatBlock,
  placeStage,
  removeSeatBlock,
  removeZone,
  renameSeatBlock,
  rotateSeatBlock,
  type EventPath,
  type EventWizard,
  type FloorPlan,
  type NewZone,
  type Point,
  type SeatingTemplate,
  type StaffSeats,
  type Zone,
} from "./eventSetupApi";
import { FormDialog } from "@/shared/ui/FormDialog";
import { CANVAS_MARGIN, SeatCanvas } from "./SeatCanvas";
import { normalizeAngle, withActivation, withAttribute, withBlockAngle, withBlockPosition, withZone } from "./seatEditorState";
import { SeatPanel } from "./SeatPanel";
import { rowsOfZone } from "@/shared/seatmap/describeSeats";
import { SetupFrame, type Detour } from "./SetupFrame";
import { exclusionOf, type StaffSession } from "./staffSeats";
import { TemplatePicker } from "./TemplatePicker";
import { useChangeNotice } from "./useChangeNotice";
import { useFloorPlanEdit } from "./useFloorPlanEdit";
import { ZoneDialog } from "./ZoneDialog";
import { ZonePanel } from "./ZonePanel";
import { summarizeZones } from "./zoneSummary";

/** 3단계 좌석·구역 — 배치도 에디터 */
export function SeatMapStep({ path, wizard, detour }: StepProps & { detour?: Detour }) {
  const floorPlan = useQuery({ queryKey: eventPartKey(path, "floor-plan"), queryFn: () => getFloorPlan(path) });
  const staffSeats = useQuery({ queryKey: eventPartKey(path, "staff-seats"), queryFn: () => getStaffSeats(path) });
  return (
    <QueryView query={floorPlan}>
      {(plan) => (
        <QueryView query={staffSeats}>{({ sessions }) => <SeatMapEditor path={path} wizard={wizard} plan={plan} sessions={sessions} detour={detour} />}</QueryView>
      )}
    </QueryView>
  );
}

/** 좌석 한 칸(20)을 Figma처럼 32px로 그리는 배율 */
const DEFAULT_SCALE = 1.6;
const SCALES = [0.4, 0.6, 0.8, 1.2, DEFAULT_SCALE, 2.4, 3.2];
/** 넓은 화면에서 도구와 오른쪽 칸, 여백이 쓰는 너비(px) */
const SIDES_WIDTH = 68 + 320 + 66;
const NARROW_PADDING = 34;
/** 새 블록을 놓을 때 옆 블록과 띄우는 거리 */
const BLOCK_GAP = 2 * SEAT_PITCH;

type OpenDialog =
  | { kind: "templates" }
  | { kind: "replace-blocks"; template: SeatingTemplate }
  | { kind: "add-block" }
  | { kind: "remove-block"; blockId: number }
  | { kind: "zone"; zone?: Zone }
  | { kind: "remove-zone"; zone: Zone };

type SeatMapEditorProps = { path: EventPath; wizard: EventWizard; plan: FloorPlan; sessions: StaffSeats["sessions"]; detour?: Detour };

function SeatMapEditor({ path, wizard, plan, sessions, detour }: SeatMapEditorProps) {
  const { edit, save, pending } = useFloorPlanEdit(path);
  const { saveWithNotice, dialog: changeNoticeDialog } = useChangeNotice();
  const [selectedSeats, setSelectedSeats] = useState<ReadonlySet<number>>(new Set());
  const [selectedBlockId, setSelectedBlockId] = useState<number>();
  const [staffSession, setStaffSession] = useState<StaffSession>("all");
  const [scale, setScale] = useState(() => initialScale(plan));
  const [dialog, setDialog] = useState<OpenDialog>();
  const close = () => setDialog(undefined);

  // 다른 사람이 지운 좌석과 블록은 고른 것에서 뺀다
  const seatIds = new Set(plan.blocks.flatMap(({ seats }) => seats.map(({ seatId }) => seatId)));
  const selected = new Set([...selectedSeats].filter((seatId) => seatIds.has(seatId)));
  const selectedBlock = plan.blocks.find(({ blockId }) => blockId === selectedBlockId);
  const hasBlocks = plan.blocks.length > 0;
  const scaleIndex = SCALES.indexOf(scale);
  const exclusion = exclusionOf(sessions, staffSession);
  const removedCount = plan.blocks.flatMap(({ seats }) => seats).filter(({ active }) => !active).length;

  function selectSeats(next: ReadonlySet<number>) {
    setSelectedSeats(next);
    setSelectedBlockId(undefined);
  }

  function selectBlock(blockId: number | undefined) {
    setSelectedBlockId(blockId);
    setSelectedSeats(new Set());
  }

  function pickTemplate(template: SeatingTemplate) {
    if (hasBlocks) {
      setDialog({ kind: "replace-blocks", template });
    } else if (template.blocks.length === 0) {
      setDialog({ kind: "add-block" });
    } else {
      void applyTemplate(template, false);
    }
  }

  async function applyTemplate({ template, blocks }: SeatingTemplate, replaceBlocks: boolean) {
    close();
    selectBlock(undefined);
    if (await edit(() => applySeatingTemplate(path, { template, replaceBlocks }))) {
      setScale(initialScale({ blocks }));
    }
  }

  async function addBlock(values: FormData) {
    await save(() =>
      addSeatBlock(path, {
        name: textOf(values, "name").trim() || null,
        rows: Number(textOf(values, "rows")),
        columns: Number(textOf(values, "columns")),
        position: nextBlockPosition(plan),
      }),
    );
  }

  const assign = (zoneId: number | null) => edit(() => assignSeats(path, [...selected], zoneId), (current) => withZone(current, selected, zoneId));
  const activate = (active: boolean) =>
    edit(() => activateSeats(path, [...selected], active), (current) => withActivation(current, selected, active));

  function exclude(excluded: boolean) {
    const activeSeats = plan.blocks.flatMap(({ seats }) => seats).filter(({ seatId, active }) => active && selected.has(seatId));
    const sessionIds = staffSession === "all" ? undefined : [staffSession];
    void edit(() => changeSeatExclusion(path, { seatIds: activeSeats.map(({ seatId }) => seatId), excluded, sessionIds }));
  }

  function rotate(blockId: number, degrees: number) {
    const angle = normalizeAngle(degrees);
    void edit(() => rotateSeatBlock({ ...path, blockId }, angle), (current) => withBlockAngle(current, blockId, angle));
  }

  async function saveZone(zone: NewZone, existing: Zone | undefined) {
    await save(() => (existing ? changeZone({ ...path, zoneId: existing.zoneId }, zone) : addZone(path, zone)));
  }

  return (
    <SetupFrame
      organizerId={path.organizerId}
      wizard={wizard}
      step="SEATING"
      width="full"
      detour={detour}
      saving={pending}
      footnote="데스크톱 우선 · 휴대폰에서도 템플릿·블록·구역 배정까지 됩니다 (개별 좌석은 확대해서)"
    >
      <div className="flex flex-1 flex-col lg:flex-row">
        <div
          role="toolbar"
          aria-label="배치도 도구"
          className="flex items-center gap-xs border-b border-border-default bg-bg-surface p-sm lg:w-[68px] lg:flex-col lg:border-e lg:border-b-0 lg:py-md"
        >
          <Tool label="템플릿 고르기" icon={<LayoutGrid aria-hidden className="size-icon-lg" />} onClick={() => setDialog({ kind: "templates" })} />
          <Tool label="블록 추가" icon={<Plus aria-hidden className="size-icon-lg" />} onClick={() => setDialog({ kind: "add-block" })} />
          <Tool
            label="고른 자리 지우기"
            icon={<Eraser aria-hidden className="size-icon-lg" />}
            disabled={selected.size === 0}
            onClick={() => activate(false)}
          />
          <Tool
            label="고른 블록 지우기"
            icon={<Trash2 aria-hidden className="size-icon-lg" />}
            disabled={!selectedBlock}
            onClick={() => selectedBlock && setDialog({ kind: "remove-block", blockId: selectedBlock.blockId })}
          />
          <Tool
            label="고른 블록 돌리기"
            icon={<RotateCw aria-hidden className="size-icon-lg" />}
            disabled={!selectedBlock}
            onClick={() => selectedBlock && rotate(selectedBlock.blockId, selectedBlock.angleDegrees + 15)}
          />
        </div>

        <div className="relative flex min-h-[420px] min-w-0 flex-1 flex-col bg-bg-canvas">
          {hasBlocks ? (
            <>
              <div
                className="flex flex-1 flex-col items-start gap-md overflow-auto p-md lg:max-h-[calc(100dvh-210px)] lg:p-2xl"
                onClick={(event) => event.target === event.currentTarget && selectBlock(undefined)}
              >
                <div className="mx-auto rounded-lg border border-border-default bg-bg-surface">
                  <SeatCanvas
                    plan={plan}
                    scale={scale}
                    selectedSeats={selected}
                    excludedSeats={exclusion.excluded}
                    onSelectSeats={selectSeats}
                    layout={{
                      selectedBlockId,
                      onSelectBlock: selectBlock,
                      onMoveBlock: (blockId, position) =>
                        edit(() => moveSeatBlock({ ...path, blockId }, position), (current) => withBlockPosition(current, blockId, position)),
                      onMoveStage: (position) => edit(() => placeStage(path, position), (current) => ({ ...current, stagePosition: position })),
                    }}
                  />
                </div>
                <div className="mx-auto flex flex-wrap items-center gap-x-lg gap-y-2xs">
                  {summarizeZones(plan)
                    .filter(({ kind }) => kind === "DESIGNATED")
                    .map(({ zoneId, name, color, seatCount }) => (
                      <ZoneLegendItem key={zoneId} color={color} name={`${name} · ${seatCount}`}>
                        {rowsOfZone(plan.blocks, zoneId)}
                      </ZoneLegendItem>
                    ))}
                  <span className="text-body-small text-text-secondary">
                    선택 중 {selected.size} · 지운 자리 {removedCount}
                    {exclusion.excluded.size > 0 && ` · 자물쇠는 관계자석 ${exclusion.excluded.size}`}
                  </span>
                </div>
              </div>
              <div className="absolute end-md bottom-md flex gap-2xs rounded-md border border-border-default bg-bg-surface-raised shadow-raised">
                <Tool
                  label="작게 보기"
                  icon={<ZoomOut aria-hidden className="size-icon-lg" />}
                  disabled={scaleIndex === 0}
                  onClick={() => setScale(SCALES[scaleIndex - 1])}
                />
                <Tool
                  label="크게 보기"
                  icon={<ZoomIn aria-hidden className="size-icon-lg" />}
                  disabled={scaleIndex === SCALES.length - 1}
                  onClick={() => setScale(SCALES[scaleIndex + 1])}
                />
              </div>
            </>
          ) : (
            <div className="mx-auto flex w-full max-w-[520px] flex-col gap-md px-md py-3xl">
              <div className="flex flex-col gap-2xs">
                <h2 className="text-heading-medium text-text-primary">비슷한 크기에서 시작하세요</h2>
                <p className="text-body-medium text-text-secondary">
                  고른 뒤에 얼마든지 고칠 수 있습니다. 좌석 번호가 없는 행사면 배치도 없이 수량형 구역만 더해 주세요.
                </p>
              </div>
              <TemplatePicker disabled={pending} onPick={pickTemplate} />
            </div>
          )}
        </div>

        <aside
          aria-label="고른 것과 구역"
          className="flex flex-col gap-2xl border-t border-border-default bg-bg-surface p-lg lg:max-h-[calc(100dvh-210px)] lg:w-[320px] lg:shrink-0 lg:overflow-y-auto lg:border-s lg:border-t-0"
        >
          {selected.size > 0 && (
            <SeatPanel
              plan={plan}
              selectedSeats={selected}
              onAssign={assign}
              onChangeAttribute={(attribute) =>
                edit(() => changeSeatAttribute(path, [...selected], attribute), (current) => withAttribute(current, selected, attribute))
              }
              onActivate={activate}
              onAddZone={() => setDialog({ kind: "zone" })}
              sessions={sessions}
              staffSession={staffSession}
              onStaffSessionChange={setStaffSession}
              exclusion={exclusion}
              onExclude={exclude}
            />
          )}
          {selectedBlock && (
            <BlockPanel
              key={selectedBlock.blockId}
              block={selectedBlock}
              onRename={(name) =>
                save(() => saveWithNotice((notice) => renameSeatBlock({ ...path, blockId: selectedBlock.blockId }, name, notice)))
              }
              onRotate={(degrees) => rotate(selectedBlock.blockId, degrees)}
              onSelectSeats={() => selectSeats(new Set(selectedBlock.seats.map(({ seatId }) => seatId)))}
              onRemove={() => setDialog({ kind: "remove-block", blockId: selectedBlock.blockId })}
            />
          )}
          {hasBlocks && selected.size === 0 && !selectedBlock && (
            <p className="rounded-md bg-bg-subtle p-md text-body-small text-text-secondary">
              좌석을 누르거나 끌어서 고르고, 열 번호를 누르면 한 줄을 고릅니다. 블록 이름과 무대는 끌어서 옮깁니다.
            </p>
          )}
          <ZonePanel
            plan={plan}
            staffSeatCount={exclusion.excluded.size}
            onAdd={() => setDialog({ kind: "zone" })}
            onEdit={(zone) => setDialog({ kind: "zone", zone })}
            onRemove={(zone) => setDialog({ kind: "remove-zone", zone })}
          />
        </aside>
      </div>

      {dialog?.kind === "templates" && (
        <Dialog
          open
          title="템플릿 고르기"
          onClose={close}
          actions={
            <Button variant="secondary" size="medium" onClick={close}>
              닫기
            </Button>
          }
        >
          <TemplatePicker disabled={pending} onPick={pickTemplate} />
        </Dialog>
      )}
      {dialog?.kind === "replace-blocks" && (
        <ConfirmDialog
          title="지금 배치를 지울까요?"
          confirmLabel="지우고 바꾸기"
          onConfirm={() => void applyTemplate(dialog.template, true)}
          onClose={close}
        >
          블록 {plan.blocks.length}개와 그 좌석을 지우고 ‘{dialog.template.name}’ 배치에서 다시 시작합니다. 구역과 가격은 남지만 좌석은 다시 칠해야 합니다.
        </ConfirmDialog>
      )}
      {dialog?.kind === "add-block" && (
        <FormDialog
          title="블록 추가"
          submitLabel="추가하기"
          onSubmit={addBlock}
          onClose={close}
          fieldOfCode={{ BLOCK_NAME_ALREADY_TAKEN: "name", BLOCK_NAME_TAKEN_BY_ZONE: "name" }}
        >
          {(fieldErrors) => (
            <>
              <TextField
                size="medium"
                label="블록 이름 (선택)"
                name="name"
                maxLength={20}
                autoComplete="off"
                placeholder="1층"
                helper="예: 1층, 좌측 · 비우면 블록 1처럼 붙입니다"
                error={fieldErrors.name}
              />
              <div className="grid grid-cols-2 items-start gap-md">
                <TextField size="medium" type="number" min={1} max={50} label="행 (가로줄 수)" name="rows" defaultValue={10} error={fieldErrors.rows} />
                <TextField size="medium" type="number" min={1} max={50} label="열 (한 줄의 자리)" name="columns" defaultValue={10} error={fieldErrors.columns} />
              </div>
            </>
          )}
        </FormDialog>
      )}
      {dialog?.kind === "remove-block" && (
        <ConfirmDialog
          title="블록을 지울까요?"
          confirmLabel="블록 지우기"
          onConfirm={() => {
            close();
            selectBlock(undefined);
            void edit(
              () => removeSeatBlock({ ...path, blockId: dialog.blockId }),
              (current) => ({ ...current, blocks: current.blocks.filter(({ blockId }) => blockId !== dialog.blockId) }),
            );
          }}
          onClose={close}
        >
          이 블록의 좌석과 칠해 둔 구역이 함께 사라집니다.
        </ConfirmDialog>
      )}
      {dialog?.kind === "zone" && (
        <ZoneDialog zones={plan.zones} zone={dialog.zone} onSave={(zone) => saveZone(zone, dialog.zone)} onClose={close} />
      )}
      {dialog?.kind === "remove-zone" && (
        <ConfirmDialog
          title={`${dialog.zone.name} 구역을 지울까요?`}
          confirmLabel="구역 지우기"
          onConfirm={() => {
            close();
            void edit(() => removeZone({ ...path, zoneId: dialog.zone.zoneId }));
          }}
          onClose={close}
        >
          {dialog.zone.kind === "DESIGNATED"
            ? "이 구역으로 칠한 좌석은 구역을 정하지 않은 좌석이 됩니다."
            : "이 구역의 정원과 가격이 사라집니다."}
        </ConfirmDialog>
      )}
      {changeNoticeDialog}
    </SetupFrame>
  );
}

function Tool(props: { label: string; icon: ReactNode; disabled?: boolean; onClick: () => void }) {
  return <IconButton {...props} />;
}

type ConfirmDialogProps = { title: string; confirmLabel: string; onConfirm: () => void; onClose: () => void; children: ReactNode };

function ConfirmDialog({ title, confirmLabel, onConfirm, onClose, children }: ConfirmDialogProps) {
  return (
    <Dialog
      open
      title={title}
      onClose={onClose}
      actions={
        <>
          <Button variant="secondary" size="medium" onClick={onClose}>
            취소
          </Button>
          <Button variant="danger" size="medium" onClick={onConfirm}>
            {confirmLabel}
          </Button>
        </>
      }
    >
      {children}
    </Dialog>
  );
}

/** 가로가 다 보이는 가장 큰 배율로 연다. 좌석이 Figma보다 커지지는 않는다 */
function initialScale({ stagePosition, blocks }: { stagePosition?: Point | null; blocks: readonly BlockPlacement[] }): number {
  const { left, right } = mapBounds(stagePosition, blocks);
  const isWide = window.matchMedia("(min-width: 64rem)").matches;
  const available = window.innerWidth - (isWide ? SIDES_WIDTH : NARROW_PADDING);
  const fitting = SCALES.filter((scale) => scale <= DEFAULT_SCALE && (right - left + 2 * CANVAS_MARGIN) * scale <= available);
  return fitting.at(-1) ?? SCALES[0];
}

/** 지금 있는 블록들의 오른쪽 옆 */
function nextBlockPosition({ blocks }: FloorPlan) {
  const bounds = blocks.map(blockBounds);
  return bounds.length === 0
    ? { x: 0, y: 0 }
    : { x: Math.round(Math.max(...bounds.map(({ right }) => right))) + BLOCK_GAP, y: Math.round(Math.min(...bounds.map(({ top }) => top))) };
}
