package com.ticketon.application.event.port.in;

import com.ticketon.domain.event.EventErrorCode;
import java.util.List;

/**
 * 큰 변경을 예매자에게 알릴지 고르지 않아 저장하지 않았다(docs/04 "예매자에게 알리기"). 화면이 창에 보일 비교와 예매자 수를 담는다. 같은 입력에
 * 결정을 더해 다시 부르면 저장한다.
 */
public class ChangeNoticeRequiredException extends RuntimeException {

    private final transient List<ChangeComparison> changes;
    private final int audienceCount;

    public ChangeNoticeRequiredException(List<ChangeComparison> changes, int audienceCount) {
        super(EventErrorCode.CHANGE_NOTICE_REQUIRED.code());
        this.changes = List.copyOf(changes);
        this.audienceCount = audienceCount;
    }

    /** 바꾸기 전 → 바꾼 뒤. */
    public List<ChangeComparison> changes() {
        return changes;
    }

    /** 알리면 받는 예매자 수. */
    public int audienceCount() {
        return audienceCount;
    }
}
