package com.carrental.identity.config;

import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/**
 * ADR-0006, BR-120/803/809/810: danh tính chỉ dành cho HTTP integration test có PostgreSQL thật.
 * Chỉ thay nguồn JWKS bằng server loopback; giữ nguyên decoder, filter, use case và SQL production.
 * Không dùng Keycloak local, password grant, mock người gọi hay cấu hình bỏ qua phân quyền.
 * Mỗi context sở hữu khóa và server riêng; chỉ lớp test import tường minh mới được sử dụng.
 */
@TestConfiguration(proxyBeanMethods = false)
public class HttpIdentityTestConfiguration {
    /** Tạo issuer độc lập, không kéo Clock hoặc datasource lên sớm khi đăng ký thuộc tính động. */
    @Bean(destroyMethod = "close")
    TestJwtIssuer testJwtIssuer() throws Exception {
        return new TestJwtIssuer();
    }

    /** Chỉ trỏ cấu hình issuer tới server của context test; không thay JwtDecoder bằng bean giả. */
    @Bean
    DynamicPropertyRegistrar testJwtProperties(TestJwtIssuer issuer) {
        return registry -> {
            registry.add("car-rental.identity.keycloak.base-url", issuer::baseUrl);
            registry.add("car-rental.identity.keycloak.realm", () -> "http-test");
        };
    }

    /** Khóa riêng chỉ ở bộ nhớ; JWKS chỉ công bố khóa công khai, không ghi token vào log. */
    public static final class TestJwtIssuer implements AutoCloseable {
        private static final AtomicLong FRESH_CUSTOMERS = new AtomicLong();
        private final RSAKey key;
        private final HttpServer server;
        private final String adminSubject = UUID.randomUUID().toString();
        private final String customerSubject = UUID.randomUUID().toString();
        private final String anotherCustomerSubject = UUID.randomUUID().toString();
        private final String verifierSubject = UUID.randomUUID().toString();
        private final String staffSubject = UUID.randomUUID().toString();
        private final String accountantSubject = UUID.randomUUID().toString();
        private final String managerSubject = UUID.randomUUID().toString();

        /** Lắng nghe đúng loopback và cổng ngẫu nhiên; không mở server fixture ra mạng LAN. */
        private TestJwtIssuer() throws Exception {
            key = new RSAKeyGenerator(2048).keyID(UUID.randomUUID().toString()).generate();
            byte[] jwks = new JWKSet(key.toPublicJWK()).toString().getBytes(StandardCharsets.UTF_8);
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            String path = "/realms/http-test/protocol/openid-connect/certs";
            server.createContext(path, exchange -> {
                try (exchange) {
                    if (!"GET".equals(exchange.getRequestMethod())
                            || !path.equals(exchange.getRequestURI().getPath())) {
                        exchange.sendResponseHeaders(404, -1);
                        return;
                    }
                    exchange.getResponseHeaders().set("Content-Type", "application/json");
                    exchange.sendResponseHeaders(200, jwks.length);
                    exchange.getResponseBody().write(jwks);
                }
            });
            server.start();
        }

        /** URL thuộc server test, dùng chung cho cấu hình decoder và claim issuer đã ký. */
        private String baseUrl() {
            return "http://127.0.0.1:" + server.getAddress().getPort();
        }

        /** BR-803/810: ADMIN dùng admin-web, không kiêm CUSTOMER để che lỗi chọn audience/vai. */
        public String adminToken(Clock clock) {
            return token(clock, adminSubject, "+84910000001", "ADMIN", "admin-web");
        }

        /** BR-120: CUSTOMER có bằng chứng điều khoản thử, không mang vai nhân viên hay quyền admin. */
        public String customerToken(Clock clock) {
            return token(clock, customerSubject, "+84910000002", "CUSTOMER", "customer-web");
        }

        /** Khách thứ hai có danh tính độc lập để kiểm chống truy cập chéo bằng JWT thật. */
        public String anotherCustomerToken(Clock clock) {
            return token(clock, anotherCustomerSubject, "+84910000003", "CUSTOMER", "customer-web");
        }

        /** Khách thử mới mỗi lần để kiểm danh sách rỗng và sở hữu, không cần xoá hồ sơ giữa các test. */
        public String newCustomerToken(Clock clock) {
            return token(clock, UUID.randomUUID().toString(), "+8492%07d".formatted(FRESH_CUSTOMERS.incrementAndGet()),
                    "CUSTOMER", "customer-web");
        }

        /** BR-130/809: verifier chỉ mang vai xác minh trên token admin-web, không kiêm ADMIN/CUSTOMER. */
        public String documentVerifierToken(Clock clock) {
            return token(clock, verifierSubject, "+84910000008", "DOCUMENT_VERIFIER", "admin-web");
        }

        /** BR-130: nhân viên chi nhánh qua được namespace admin nhưng không được xem giấy tờ khách. */
        public String branchStaffToken(Clock clock) {
            return token(clock, staffSubject, "+84910000009", "BRANCH_STAFF", "admin-web");
        }

        public String accountantToken(Clock clock) {
            return token(clock, accountantSubject, "+84910000010", "ACCOUNTANT", "admin-web");
        }

        public String branchManagerToken(Clock clock) {
            return token(clock, managerSubject, "+84910000011", "BRANCH_MANAGER", "admin-web");
        }

        /** BR-130/809: danh tính mới có vai khách và quyền xác minh, dùng JWT thật để thử tự xác minh. */
        public String newReviewerCustomerToken(Clock clock, String reviewerRole) {
            if (!List.of("ADMIN", "DOCUMENT_VERIFIER").contains(reviewerRole)) {
                throw new IllegalArgumentException("A document reviewer role is required.");
            }
            return token(clock, UUID.randomUUID().toString(), "+8492%07d".formatted(FRESH_CUSTOMERS.incrementAndGet()),
                    List.of(reviewerRole, "CUSTOMER"), "admin-web");
        }

        /** Ký RS256 theo Clock của ứng dụng test, kể cả test dùng mốc cố định khác đồng hồ máy. */
        private String token(Clock clock, String subject, String phone, String role, String client) {
            return token(clock, subject, phone, List.of(role), client);
        }

        /** Ký bộ vai tường minh; thêm bằng chứng điều khoản khi có CUSTOMER, không giả CallerDirectory. */
        private String token(Clock clock, String subject, String phone, List<String> roles, String client) {
            var now = clock.instant();
            var claims = new JWTClaimsSet.Builder().issuer(baseUrl() + "/realms/http-test")
                    .subject(subject).audience("car-rental-api").issueTime(Date.from(now.minusSeconds(1)))
                    .expirationTime(Date.from(now.plusSeconds(300))).claim("typ", "Bearer")
                    .claim("azp", client).claim("phone_number", phone)
                    .claim("realm_access", Map.of("roles", roles));
            if (roles.contains("CUSTOMER")) {
                claims.claim("terms_version", "http-test-terms-v1")
                        .claim("consented_at", "2026-01-01T00:00:00Z");
            }
            var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256)
                    .type(JOSEObjectType.JWT).keyID(key.getKeyID()).build(), claims.build());
            try {
                jwt.sign(new RSASSASigner(key));
                return jwt.serialize();
            } catch (com.nimbusds.jose.JOSEException failure) {
                throw new IllegalStateException("Could not sign the HTTP test token.", failure);
            }
        }

        /** Đóng server khi Spring đóng context, không giữ cổng hoặc khóa dùng chung giữa các lớp test. */
        @Override
        public void close() {
            server.stop(0);
        }
    }
}
