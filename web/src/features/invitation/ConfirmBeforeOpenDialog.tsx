import { Button } from "@/shared/ui/Button";
import { Dialog } from "@/shared/ui/Dialog";

type ConfirmBeforeOpenDialogProps = { open: boolean; pending: boolean; onConfirm: () => void; onClose: () => void };

/** 판매 대기에서 발권할 때마다 묻는다 — 새로 잠기는 좌석과 회차가 생긴다(docs/09) */
export function ConfirmBeforeOpenDialog({ open, pending, onConfirm, onClose }: ConfirmBeforeOpenDialogProps) {
  return (
    <Dialog
      open={open}
      title="초대권을 발권하면 예매가 열린 것과 같은 수정 제한이 걸립니다"
      onClose={onClose}
      actions={
        <>
          <Button variant="secondary" size="medium" onClick={onClose}>
            취소
          </Button>
          <Button size="medium" pending={pending} onClick={onConfirm}>
            발권
          </Button>
        </>
      }
    >
      <ul>
        <li>· 초대권이 걸린 좌석은 옮기거나 지울 수 없습니다</li>
        <li>· 그 회차·구역은 지울 수 없습니다 (회차 시간은 바꿀 수 있고, 받은 사람에게 알림이 갑니다)</li>
        <li>· 장소를 바꾸려면 관리자 승인이 필요합니다</li>
        <li>· 이 행사는 삭제할 수 없고 취소만 할 수 있습니다</li>
      </ul>
      <p className="mt-lg">가격·소개·빈 좌석 추가는 계속 고칠 수 있습니다.</p>
    </Dialog>
  );
}
