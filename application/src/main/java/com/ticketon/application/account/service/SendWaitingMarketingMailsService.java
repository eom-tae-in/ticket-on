package com.ticketon.application.account.service;

import com.ticketon.application.account.port.in.SendWaitingMarketingMailsUseCase;
import com.ticketon.application.account.port.out.MarketingMailRepository;
import com.ticketon.domain.policy.ProposedPolicy;
import org.springframework.stereotype.Service;

@Service
public class SendWaitingMarketingMailsService implements SendWaitingMarketingMailsUseCase {

    private final MarketingMailRepository mailRepository;
    private final MarketingMailDeliverer deliverer;

    SendWaitingMarketingMailsService(MarketingMailRepository mailRepository, MarketingMailDeliverer deliverer) {
        this.mailRepository = mailRepository;
        this.deliverer = deliverer;
    }

    @Override
    public int sendWaiting() {
        return EachIndependently.count("광고 메일", mailRepository.findWaiting(ProposedPolicy.MARKETING_MAIL_BATCH_SIZE), deliverer::deliver);
    }
}
