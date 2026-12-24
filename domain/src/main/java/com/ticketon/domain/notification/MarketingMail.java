package com.ticketon.domain.notification;

import com.ticketon.common.ServiceSender;
import com.ticketon.domain.policy.ProposedPolicy;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * 관리자가 쓰는 광고 메일(docs/12 "마케팅 발송"). 제목의 (광고), 보낸 곳, 수신 거부 방법은 관리자가 적지 않아도 늘 붙는다.
 *
 * @param title (광고)를 뺀 제목. 적어 넣었으면 떼어 낸다
 * @param body  관리자가 쓴 본문
 */
public record MarketingMail(String title, String body) {

    private static final Pattern TYPED_PREFIX = Pattern.compile("^(\\s*\\(광고\\)\\s*)+");

    public MarketingMail {
        title = TYPED_PREFIX.matcher(Objects.requireNonNull(title, "title")).replaceFirst("").strip();
        body = Objects.requireNonNull(body, "body").strip();
        requireLength(title, ProposedPolicy.MARKETING_MAIL_TITLE_MAXIMUM_LENGTH);
        requireLength(body, ProposedPolicy.MARKETING_MAIL_BODY_MAXIMUM_LENGTH);
    }

    /** @param unsubscribe 받는 사람마다 다른 수신 거부 주소 */
    public NotificationContent contentFor(ServiceSender sender, String unsubscribe) {
        return new NotificationContent(title, """
                %s

                ---
                %s
                수신 거부: %s
                """.formatted(body, sender.signature(), unsubscribe));
    }

    private static void requireLength(String text, int maximum) {
        if (text.isEmpty() || text.length() > maximum) {
            throw new IllegalArgumentException("광고 메일에 적는 글의 길이가 맞지 않습니다: " + text.length());
        }
    }
}
