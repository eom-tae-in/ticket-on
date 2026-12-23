package com.ticketon.application.pricing.service;

import com.ticketon.application.pricing.port.out.BundleProductRepository;
import com.ticketon.domain.event.SessionChoiceRestrictionChanged;
import com.ticketon.domain.pricing.BundleProduct;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 행사(①)의 회차 선택 제약이 바뀌었다는 알림({@link SessionChoiceRestrictionChanged})을 듣고, 묶음권이 있는 행사에서 '행사 전체에서 한 회차만'을 켜면
 * 막는다({@link BundleProduct#requireSellableUnder}) — 관객이 살 수 없는 3일권이 목록에 뜨지 않게 한다(docs/06 "회차 선택 제약"). 반대 차례(제약을 켠
 * 행사에 묶음권 추가)는 묶음권 추가가 막는다({@link AddBundleProductService}).
 * <p>
 * <b>발행한 유스케이스의 트랜잭션 안에서 동기로 돈다</b> — 막히면 예외를 던져 5단계 저장이 함께 되돌려진다(409). 발행한 흐름과 묶음권 추가가 같은
 * 행사 줄을 FOR UPDATE로 쥐므로, 둘을 거의 동시에 켜도 뒤의 것이 막힌다.
 */
@Component
class BundlesFitSessionChoice {

    private final BundleProductRepository bundleProductRepository;

    BundlesFitSessionChoice(BundleProductRepository bundleProductRepository) {
        this.bundleProductRepository = bundleProductRepository;
    }

    /**
     * @throws com.ticketon.domain.error.RuleViolationException 묶음권이 있는데 '행사 전체에서 한 회차만'으로 바꿨으면
     */
    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    public void sessionChoiceChanged(SessionChoiceRestrictionChanged notice) {
        if (!bundleProductRepository.findByEventId(notice.eventId()).isEmpty()) {
            BundleProduct.requireSellableUnder(notice.sessionChoice(), notice.eventId());
        }
    }
}
