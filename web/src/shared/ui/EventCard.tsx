import { ImageOff } from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import { Badge, type BadgeTone } from "./Badge";

type EventCardProps = {
  href: string;
  title: string;
  posterUrl?: string | null;
  /** 3.10 – 3.22 */
  period: string;
  venueName: string;
  organizerName: string;
  badge?: { tone: BadgeTone; label: string };
};

/** Figma Event Card — 목록의 행사 하나. 카드 전체가 행사 상세로 가는 링크다 */
export function EventCard({ href, title, posterUrl, period, venueName, organizerName, badge }: EventCardProps) {
  return (
    <Link href={href} className="flex min-w-0 flex-col gap-xs rounded-md">
      <span className="relative flex aspect-[3/4] w-full items-center justify-center overflow-hidden rounded-md bg-bg-muted">
        {posterUrl ? (
          // 저장소가 정해 둔 그림을 그대로 보인다. 제목이 바로 아래에 있어 그림의 이름은 비운다
          <Image src={posterUrl} alt="" fill sizes="(min-width: 768px) 25vw, 50vw" className="object-cover" />
        ) : (
          <ImageOff aria-hidden className="size-icon-xl text-icon-disabled" />
        )}
      </span>
      <span className="flex min-w-0 flex-col items-start gap-2xs">
        {badge && <Badge tone={badge.tone}>{badge.label}</Badge>}
        <span className="line-clamp-2 text-heading-small text-text-primary">{title}</span>
        <span className="text-body-small text-text-secondary">{period}</span>
        <span className="text-body-small text-text-secondary">{venueName}</span>
        <span className="text-caption text-text-tertiary">{organizerName}</span>
      </span>
    </Link>
  );
}
