package com.carrental.identity.adapter.in.rest;

import com.carrental.PostgresTestConfiguration;
import com.carrental.identity.config.HttpIdentityTestConfiguration;
import com.carrental.identity.config.HttpIdentityTestConfiguration.TestJwtIssuer;
import com.carrental.shared.sql.SensitiveSql;
import com.carrental.shared.sql.SqlLoader;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.JsonNode;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Duration;
import java.util.HashSet;
import java.util.Set;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

/** HTTP/JWT/use case/AES/PostgreSQL thật, không mock quyền hay persistence. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({PostgresTestConfiguration.class, HttpIdentityTestConfiguration.class})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class BankAccountApiIntegrationTest {
    private static final String PATH = "/api/v1/client/accounts/me/bank-account";
    private static final String BODY = """
            {"bankCode":"LOCAL TEST","accountNumber":"0000123456","accountHolder":"LOCAL TEST HOLDER"}
            """;
    @LocalServerPort int port;
    @Autowired Clock clock;
    @Autowired TestJwtIssuer tokens;
    @Autowired ObjectMapper json;
    @Autowired NamedParameterJdbcTemplate jdbc;
    @Autowired SqlLoader sqlLoader;
    private String token;
    @BeforeEach void freshCustomer() { token = tokens.newCustomerToken(clock); }

    /** Chưa đăng ký 404; PUT/GET giữ đúng ba trường và số 0 đầu; PUT lặp/cập nhật không sinh tài nguyên mới. */
    @Test void createsReadsAndReplacesOwnBankAccount() throws Exception {
        failure(call(token, "GET", PATH, null), 404, "BANK_ACCOUNT_NOT_FOUND");
        var saved = success(call(token, "PUT", PATH, BODY));
        assertEquals(Set.of("bankCode", "accountNumber", "accountHolder"), keys(saved));
        assertEquals("0000123456", saved.path("accountNumber").asString());
        assertEquals(saved, success(call(token, "GET", PATH, null)));
        assertEquals(saved, success(call(token, "PUT", PATH, BODY)));
        String updated = BODY.replace("0000123456", "0009876543");
        assertEquals("0009876543", success(call(token, "PUT", PATH, updated)).path("accountNumber").asString());
        assertEquals(json.readTree(updated), success(call(token, "GET", PATH, null)));
    }

    /** BR-214: lượt khách mở tài khoản của mình không ghi nhật ký xem. */
    @Test void customerReadingOwnBankAccountDoesNotCreateAudit() throws Exception {
        success(call(token, "PUT", PATH, BODY));
        var response = call(token, "GET", PATH, null);
        assertEquals("0000123456", success(response).path("accountNumber").asString());
        assertEquals(0L, jdbc.queryForObject("""
                SELECT count(*) FROM audit.audit_event WHERE request_id = :requestId
                """, Map.of("requestId", response.headers().firstValue("X-Request-Id").orElseThrow()), Long.class));
    }

    /** Client khai accountCode của A không biến B thành A, ở cả đọc lẫn ghi. */
    @Test void ignoresForgedOwnerAndIsolatesCustomers() throws Exception {
        var account = success(call(token, "GET", "/api/v1/client/accounts/me", null));
        String owner = account.path("code").asString();
        var original = success(call(token, "PUT", PATH, BODY));
        String other = tokens.newCustomerToken(clock);
        failure(call(other, "GET", PATH + "?accountCode=" + owner, null), 404, "BANK_ACCOUNT_NOT_FOUND");
        // Query/header có mã A; endpoint vẫn lấy danh tính thật của B.
        String changed = BODY.replace("0000123456", "0001111111");
        success(call(other, "PUT", PATH + "?accountCode=" + owner, changed));
        assertEquals(original, success(call(token, "GET", PATH, null)));
        assertEquals("0001111111", success(call(other, "GET", PATH, null)).path("accountNumber").asString());
    }

    /** Thiếu token 401; ADMIN/STAFF không kiêm CUSTOMER đều 403 ở cả hai method. */
    @Test void rejectsUnauthenticatedAndNonCustomerRequests() throws Exception {
        for (String method : new String[]{"GET", "PUT"}) {
            failure(call(null, method, PATH, method.equals("PUT") ? BODY : null), 401, "UNAUTHENTICATED");
            for (String staff : new String[]{tokens.adminToken(clock), tokens.branchStaffToken(clock)})
                failure(call(staff, method, PATH, method.equals("PUT") ? BODY : null), 403, "ACCESS_DENIED");
        }
    }

    /** Sai body không ghi đè tài khoản đã lưu và không lộ giá trị lỗi ra response. */
    @ParameterizedTest @ValueSource(strings = {
            "{}", "null", "{", "{\"bankCode\":\"LOCAL\",\"accountNumber\":null,\"accountHolder\":\"TEST\"}",
            "{\"bankCode\":\"LOCAL\",\"accountNumber\":\"\",\"accountHolder\":\"TEST\"}",
            "{\"bankCode\":\"LOCAL\",\"accountNumber\":\"000123\",\"accountHolder\":\"PRIVATE\\nHOLDER\"}"})
    void invalidInputDoesNotOverwrite(String invalid) throws Exception {
        var original = success(call(token, "PUT", PATH, BODY));
        var response = call(token, "PUT", PATH, invalid);
        failure(response, 400, "INVALID_REQUEST"); assertFalse(response.body().contains("PRIVATE"));
        assertEquals(original, success(call(token, "GET", PATH, null)));
    }

    /** Bản mã hỏng thực sự trong PostgreSQL: không trả dữ liệu giả, không lộ SQL/class/line ra JSON. */
    @Test void hidesInternalDetailsForCorruptCiphertext() throws Exception {
        String owner = success(call(token, "GET", "/api/v1/client/accounts/me", null)).path("code").asString();
        success(call(token, "PUT", PATH, BODY));
        assertEquals(1, SensitiveSql.execute(() -> jdbc.update(sqlLoader.load("sql/identity/corrupt_bank_account_for_test.sql"),
                Map.of("accountCode", owner))));
        var response = call(token, "GET", PATH, null);
        failure(response, 500, "INTERNAL_ERROR");
        for (String secret : new String[]{"0000123456", "LOCAL TEST HOLDER", "SELECT", "ciphertext", "Exception", "com.carrental"})
            assertFalse(response.body().contains(secret));
    }
    private HttpResponse<String> call(String bearer, String method, String path, String body) throws Exception {
        var builder = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).timeout(Duration.ofSeconds(20))
                .header("Accept", "application/json").header("X-Client-Platform", "web").header("X-Client-Version", "0.0.1")
                .header("X-Account-Code", "TK-FAKE01");
        if (bearer != null) builder.header("Authorization", "Bearer " + bearer);
        if (body != null) builder.header("Content-Type", "application/json");
        builder.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
        try (var http = HttpClient.newHttpClient()) { return http.send(builder.build(), HttpResponse.BodyHandlers.ofString()); }
    }
    private JsonNode success(HttpResponse<String> response) throws Exception {
        assertEquals(200, response.statusCode()); headers(response);
        var body = json.readTree(response.body()); assertTrue(body.path("success").asBoolean()); assertTrue(body.path("error").isNull());
        return body.path("data");
    }
    private void failure(HttpResponse<String> response, int status, String code) throws Exception {
        assertEquals(status, response.statusCode()); headers(response);
        var body = json.readTree(response.body()); assertFalse(body.path("success").asBoolean());
        assertTrue(body.path("data").isNull()); assertEquals(code, body.path("error").path("code").asString());
    }
    private static void headers(HttpResponse<String> response) {
        assertTrue(response.headers().firstValue("Cache-Control").orElse("").contains("no-store"));
        assertTrue(response.headers().firstValue("X-Request-Id").orElse("").matches("[A-Za-z0-9-]{1,64}"));
    }
    private static Set<String> keys(JsonNode node) {
        var keys = new HashSet<String>(); node.properties().forEach(entry -> keys.add(entry.getKey())); return keys;
    }
}
