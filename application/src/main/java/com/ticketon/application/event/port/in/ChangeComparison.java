package com.ticketon.application.event.port.in;

import com.ticketon.domain.event.ChangeNoticeTarget;
import java.util.Objects;

/**
 * 창에 보일 변경 하나의 비교.
 *
 * @param target 무엇을 바꾸는지
 * @param before 바꾸기 전. 포스터는 공개 주소
 * @param after  바꾼 뒤. 포스터는 아직 저장하지 않아 null — 화면이 올린 그림을 갖고 있다
 */
public record ChangeComparison(ChangeNoticeTarget target, String before, String after) {

    public ChangeComparison {
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(before, "before");
    }
}
