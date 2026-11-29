package com.islandride.identityaccess.service;

import com.islandride.core.exception.BusinessRuleException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SmsGatewayConfigurationTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner();

    @Test
    @DisplayName("DevMockSmsService is loaded when mock-enabled=true")
    void devMockSmsService_loadedWhenMockEnabled() {
        contextRunner
                .withPropertyValues("islandride.sms.mock-enabled=true")
                .withUserConfiguration(DevMockSmsService.class, ProductionSmsService.class)
                .run(context -> {
                    assertThat(context).hasSingleBean(SmsService.class);
                    assertThat(context).hasBean("devMockSmsService");
                    assertThat(context).doesNotHaveBean("productionSmsService");
                    SmsService service = context.getBean(SmsService.class);
                    assertThat(service.isMockMode()).isTrue();
                });
    }

    @Test
    @DisplayName("ProductionSmsService is loaded when mock-enabled=false")
    void productionSmsService_loadedWhenMockDisabled() {
        contextRunner
                .withPropertyValues("islandride.sms.mock-enabled=false")
                .withUserConfiguration(DevMockSmsService.class, ProductionSmsService.class)
                .run(context -> {
                    assertThat(context).hasSingleBean(SmsService.class);
                    assertThat(context).hasBean("productionSmsService");
                    assertThat(context).doesNotHaveBean("devMockSmsService");
                    SmsService service = context.getBean(SmsService.class);
                    assertThat(service.isMockMode()).isFalse();
                });
    }

    @Test
    @DisplayName("ProductionSmsService throws BusinessRuleException when Twilio credentials missing")
    void productionSmsService_failsFastWhenTwilioCredentialsMissing() {
        ProductionSmsService service = new ProductionSmsService();
        ReflectionTestUtils.setField(service, "provider", "twilio");
        ReflectionTestUtils.setField(service, "twilioAccountSid", "");
        ReflectionTestUtils.setField(service, "twilioAuthToken", "");
        ReflectionTestUtils.setField(service, "twilioFromNumber", "");

        assertThatThrownBy(() -> service.sendOtp("+91", "9876543210", "123456"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("temporarily unavailable");
    }

    @Test
    @DisplayName("ProductionSmsService throws BusinessRuleException when Fast2SMS credentials missing")
    void productionSmsService_failsFastWhenFast2SmsCredentialsMissing() {
        ProductionSmsService service = new ProductionSmsService();
        ReflectionTestUtils.setField(service, "provider", "fast2sms");
        ReflectionTestUtils.setField(service, "fast2smsApiKey", "");

        assertThatThrownBy(() -> service.sendOtp("+91", "9876543210", "123456"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("temporarily unavailable");
    }
}

