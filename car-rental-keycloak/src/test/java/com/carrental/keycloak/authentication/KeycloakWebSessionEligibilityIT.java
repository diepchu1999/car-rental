package com.carrental.keycloak.authentication;

import com.carrental.keycloak.support.KeycloakLoginBrowser;
import com.carrental.keycloak.support.KeycloakOtpContainer;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import static org.junit.jupiter.api.Assertions.*;

/** BR-120/129/809: phiên web còn tồn tại vẫn phải qua kiểm vai và bằng chứng đồng ý. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class KeycloakWebSessionEligibilityIT {
    private static final ObjectMapper JSON = new ObjectMapper();
    private final KeycloakOtpContainer server = new KeycloakOtpContainer(true, true);
    private KeycloakLoginBrowser admin;
    private String adminToken;

    /** Đăng nhập quản trị trong container riêng qua đúng luồng để dùng Admin REST API. */
    @BeforeAll
    void start() throws Exception {
        server.start();
        admin = new KeycloakLoginBrowser(server.baseUri());
        admin.start("security-admin-console");
        admin.submit(Map.of("username", "+84910000001",
                "password", server.loginSecret("CAR_RENTAL_LOCAL_ADMIN_PASSWORD")));
        finishEmployeeLogin(admin);
        adminToken = admin.exchange().path("access_token").asText();
        assertFalse(adminToken.isBlank());
    }

    /** Chỉ dọn trình duyệt và tài nguyên thuộc lớp test. */
    @AfterAll
    void close() {
        if (admin != null) admin.close();
        server.close();
    }

    /** Thu hồi quyền nhân viên nhưng giữ nguyên phiên Keycloak, check-sso phải từ chối. */
    @Test
    void employeeSessionCannotResumeAfterRoleRemoval() throws Exception {
        try (var browser = new KeycloakLoginBrowser(server.baseUri())) {
            browser.startWeb("admin-web", false);
            browser.submit(Map.of("username", "+84910000002",
                    "password", server.loginSecret("CAR_RENTAL_LOCAL_STAFF_PASSWORD")));
            finishEmployeeLogin(browser);
            var initial = KeycloakLoginBrowser.claims(browser.exchange());
            assertResumesWithSameSession(browser, "admin-web", initial);

            String userId = initial.path("sub").asText();
            var role = readManagement("roles/BRANCH_STAFF");
            assertEquals(204, admin.management("DELETE", "users/" + userId + "/role-mappings/realm",
                    adminToken, JSON.writeValueAsString(List.of(role))).statusCode());
            assertFalse(StreamSupport.stream(readManagement("users/" + userId + "/role-mappings/realm")
                    .spliterator(), false).anyMatch(mapping -> "BRANCH_STAFF".equals(mapping.path("name").asText())));
            assertActiveSession(userId, initial.path("sid").asText(), "admin-web");

            assertLoginRequired(browser, "admin-web");
        }
    }

    /** Xóa cả cặp bằng chứng đồng ý của khách thử, giữ vai và phiên để kiểm riêng điều kiện consent. */
    @Test
    void customerSessionCannotResumeAfterConsentRemoval() throws Exception {
        try (var browser = new KeycloakLoginBrowser(server.baseUri())) {
            browser.startWeb("customer-web", false);
            browser.submit(Map.of("action", "send", "phone", "+84912340019"));
            verifySms(browser);
            browser.assertForm("#car-rental-terms-form");
            browser.submit(Map.of("action", "accept", "termsAccepted", "on"));
            var initial = KeycloakLoginBrowser.claims(browser.exchange());
            assertResumesWithSameSession(browser, "customer-web", initial);

            String userId = initial.path("sub").asText();
            String path = "users/" + userId;
            // Các thuộc tính nội bộ không xuất hiện trong UserRepresentation của Admin REST.
            assertEquals("consent-removed", server.callInRealm("car-rental", "remove-customer-consent",
                    Map.of("userId", userId)));
            assertTrue(StreamSupport.stream(readManagement(path + "/role-mappings/realm")
                    .spliterator(), false).anyMatch(mapping -> "CUSTOMER".equals(mapping.path("name").asText())));
            assertActiveSession(userId, initial.path("sid").asText(), "customer-web");

            assertLoginRequired(browser, "customer-web");
        }
    }

    /** Hoàn thành mật khẩu tạm và OTP với dữ liệu chỉ tồn tại trong container test. */
    private void finishEmployeeLogin(KeycloakLoginBrowser browser) throws Exception {
        verifySms(browser);
        browser.assertForm("input[name=password-new]");
        String replacement = "Replacement-" + UUID.randomUUID();
        browser.submit(Map.of("password-new", replacement, "password-confirm", replacement));
    }

    /** Dùng mã OTP giả của đúng challenge và không ghi OTP ra output. */
    private void verifySms(KeycloakLoginBrowser browser) throws Exception {
        browser.assertForm("#car-rental-sms-form");
        browser.submit(Map.of("action", "verify", "otp", server.code(browser.challengeId())));
    }

    /** Xác nhận nhánh khôi phục hoạt động trước khi thu hồi điều kiện. */
    private void assertResumesWithSameSession(KeycloakLoginBrowser browser, String client, JsonNode initial)
            throws Exception {
        browser.startWeb(client, true);
        var restored = KeycloakLoginBrowser.claims(browser.exchange());
        assertEquals(initial.path("sid"), restored.path("sid"));
        assertEquals(client, restored.path("azp").asText());
    }

    /** Phiên và client session vẫn còn, tránh test xanh do thu hồi nhầm toàn bộ phiên. */
    private void assertActiveSession(String userId, String sessionId, String client) throws Exception {
        var sessions = readManagement("users/" + userId + "/sessions");
        assertTrue(StreamSupport.stream(sessions.spliterator(), false)
                .anyMatch(session -> sessionId.equals(session.path("id").asText())
                        && StreamSupport.stream(session.path("clients").spliterator(), false)
                                .anyMatch(value -> client.equals(value.asText()))));
    }

    /** Hỏi đúng luồng thụ động và khẳng định không cấp authorization code. */
    private void assertLoginRequired(KeycloakLoginBrowser browser, String client) throws Exception {
        browser.startWeb(client, true);
        assertFalse(browser.hasCode());
        assertEquals("login_required", browser.authorizationError());
    }

    /** Đọc trạng thái hiện tại từ Admin API của server thử nghiệm. */
    private JsonNode readManagement(String path) throws Exception {
        var response = admin.management("GET", path, adminToken, "");
        assertEquals(200, response.statusCode());
        return KeycloakLoginBrowser.json(response);
    }
}
