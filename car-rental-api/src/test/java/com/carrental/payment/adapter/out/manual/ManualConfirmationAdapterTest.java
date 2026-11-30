package com.carrental.payment.adapter.out.manual;

import com.carrental.payment.application.port.out.PaymentGateway;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.support.PropertySourcesPlaceholderConfigurer;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.ClassPathResource;
import static org.junit.jupiter.api.Assertions.*;

/** YAML thật, môi trường test cô lập: không đọc .env hoặc tài khoản thật. */
class ManualConfirmationAdapterTest {
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withInitializer(context -> {
                var sources = context.getEnvironment().getPropertySources();
                sources.remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME);
                sources.remove(StandardEnvironment.SYSTEM_PROPERTIES_PROPERTY_SOURCE_NAME);
                try {
                    for (var source : new YamlPropertySourceLoader().load("application", new ClassPathResource("application.yml"))) sources.addLast(source);
                } catch (java.io.IOException error) { throw new java.io.UncheckedIOException(error); }
            }).withBean(PropertySourcesPlaceholderConfigurer.class, PropertySourcesPlaceholderConfigurer::new)
            .withUserConfiguration(ManualConfirmationAdapter.class);

    @Test void requiresCompanyBankConfigurationInsteadOfInventingDefaults() {
        runner.run(context -> assertNotNull(context.getStartupFailure()));
    }
    @Test void readsExactCompanyAccountAndDefaultTwelveHoursFromYaml() {
        configured().run(context -> {
            assertNull(context.getStartupFailure());
            assertEquals(1, context.getBeansOfType(PaymentGateway.class).size());
            var terms = context.getBean(PaymentGateway.class).depositTerms();
            assertEquals("LOCAL-TEST-BANK", terms.bankCode());
            assertEquals("0000123456", terms.accountNumber());
            assertEquals("LOCAL TEST COMPANY", terms.accountHolder());
            assertEquals(Duration.ofHours(12), terms.declaredHoldDuration());
            assertFalse(terms.toString().contains(terms.accountNumber()));
        });
    }
    @Test void acceptsConfiguredDurationWithoutRounding() {
        configured().withPropertyValues("CAR_RENTAL_PAYMENT_DECLARED_HOLD_DURATION=PT37M0.123456789S").run(context -> {
            assertNull(context.getStartupFailure());
            assertEquals(Duration.parse("PT37M0.123456789S"), context.getBean(PaymentGateway.class).depositTerms().declaredHoldDuration());
        });
    }
    @ParameterizedTest @ValueSource(strings = {"PT0S", "PT-1S", "bad", ""})
    void rejectsInvalidDurationAtStartup(String value) {
        configured().withPropertyValues("CAR_RENTAL_PAYMENT_DECLARED_HOLD_DURATION=" + value)
                .run(context -> assertNotNull(context.getStartupFailure()));
    }
    @ParameterizedTest @ValueSource(strings = {"BANK_CODE", "ACCOUNT_NUMBER", "ACCOUNT_HOLDER"})
    void rejectsBlankCompanyBankFieldAtStartup(String field) {
        configured().withPropertyValues("CAR_RENTAL_PAYMENT_COMPANY_" + field + "=")
                .run(context -> assertNotNull(context.getStartupFailure()));
    }
    @ParameterizedTest @ValueSource(strings = {"BANK_CODE", "ACCOUNT_NUMBER", "ACCOUNT_HOLDER"})
    void rejectsEachMissingCompanyBankField(String field) {
        var props = List.of("BANK_CODE=LOCAL-TEST-BANK", "ACCOUNT_NUMBER=0000123456", "ACCOUNT_HOLDER=LOCAL TEST COMPANY");
        runner.withPropertyValues(props.stream().filter(value -> !value.startsWith(field + "="))
                .map(value -> "CAR_RENTAL_PAYMENT_COMPANY_" + value).toArray(String[]::new))
                .run(context -> assertNotNull(context.getStartupFailure()));
    }
    private ApplicationContextRunner configured() {
        return runner.withPropertyValues("CAR_RENTAL_PAYMENT_COMPANY_BANK_CODE=LOCAL-TEST-BANK",
                "CAR_RENTAL_PAYMENT_COMPANY_ACCOUNT_NUMBER=0000123456", "CAR_RENTAL_PAYMENT_COMPANY_ACCOUNT_HOLDER=LOCAL TEST COMPANY");
    }
}
