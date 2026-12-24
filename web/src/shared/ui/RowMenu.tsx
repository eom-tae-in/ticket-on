import { EllipsisVertical } from "lucide-react";
import { IconButton } from "./IconButton";
import { Menu, type MenuItem } from "./Menu";

/** 표의 줄 끝에 두는 메뉴 */
export function RowMenu({ label, items }: { label: string; items: readonly MenuItem[] }) {
  return (
    <Menu
      label={label}
      align="end"
      items={items}
      trigger={(button) => (
        <IconButton {...button} size="small" label={label} icon={<EllipsisVertical aria-hidden className="size-icon-md" />} />
      )}
    />
  );
}
