package com.ticketon.batch.config;

import com.ticketon.common.ServiceSender;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** 광고 메일에 적는 보낸 곳. 연락처는 설정 {@code ticketon.service.contact-email}(환경 변수 SERVICE_CONTACT_EMAIL)에서 읽는다. */
@Configuration(proxyBeanMethods = false)
public class ServiceSenderConfiguration {

    @Bean
    public ServiceSender serviceSender(@Value("${ticketon.service.contact-email}") String contact) {
        return ServiceSender.withContact(contact);
    }
}
