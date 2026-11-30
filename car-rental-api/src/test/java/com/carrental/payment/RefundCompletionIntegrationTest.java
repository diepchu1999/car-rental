package com.carrental.payment;

import com.carrental.PostgresTestConfiguration;
import com.carrental.audit.api.AuditDirectory;
import com.carrental.identity.adapter.in.internal.ServiceCallerTestScope;
import com.carrental.identity.api.CallerRef;
import com.carrental.identity.config.HttpIdentityTestConfiguration;
import com.carrental.identity.config.HttpIdentityTestConfiguration.TestJwtIssuer;
import com.carrental.payment.api.ReceiptDirectory;
import com.carrental.payment.api.ReceiptRecording;
import com.carrental.payment.api.RefundDueDirectory;
import com.carrental.payment.api.RefundDueRef;
import com.carrental.payment.application.port.out.WriteRefundCompletionPort;
import com.carrental.pricing.api.HolidayCalendarDirectory;
import com.carrental.pricing.api.HolidayCalendarRef;
import com.carrental.shared.sql.SensitiveSql;
import com.carrental.shared.sql.SensitiveSqlFailure;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentSkipListSet;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.util.AopTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** BR-213/215: HTTP, JWT, mã hoá identity và PostgreSQL thật, nhận kết quả sau commit. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({PostgresTestConfiguration.class, HttpIdentityTestConfiguration.class})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class RefundCompletionIntegrationTest {
    private static final Instant NOW = Instant.parse("2026-11-29T03:00:00.123456Z");
    private static final String ORIGINAL_ACCOUNT = "000025001001";
    private static final String REPLACEMENT_ACCOUNT = "000025001002";
    private static final HttpClient HTTP = HttpClient.newHttpClient();
    private static final String BANK_PATH = "/api/v1/client/accounts/me/bank-account";
    @LocalServerPort private int port;
    @Autowired private TestJwtIssuer tokens;
    @Autowired private ObjectMapper mapper;
    @Autowired private ReceiptDirectory receipts;
    @Autowired private RefundDueDirectory refunds;
    @Autowired private PlatformTransactionManager transactions;
    @Autowired private NamedParameterJdbcTemplate jdbc;
    @MockitoBean(name = "applicationClock") private Clock clock;
    @MockitoSpyBean private WriteRefundCompletionPort writes;
    @MockitoSpyBean private AuditDirectory audit;
    @MockitoSpyBean private HolidayCalendarDirectory calendars;

    @BeforeEach
    void fixedClock() {
        when(clock.instant()).thenReturn(NOW);
        when(clock.getZone()).thenReturn(ZoneId.of("Asia/Ho_Chi_Minh"));
    }

    @AfterAll static void closeHttp() { HTTP.close(); }

    /** BR-214: cùng khoản và cùng requestId vẫn phải ghi riêng từng lần mở. */
    @Test
    void recordsOneBankViewAuditForEachDestinationPreparation() throws Exception {
        var fixture = fixture();
        registerBank(fixture, ORIGINAL_ACCOUNT);
        var accountant = tokens.accountantToken(clock);
        var actor = success(send("GET", "/api/v1/admin/accounts/me", null, accountant, null), 200)
                .path("code").asString();
        String requestId = random();
        var first = send("POST", path(fixture, "destination-snapshots"), null, accountant, null, requestId);
        assertEquals(ORIGINAL_ACCOUNT, success(first, 201).path("accountNumber").asString());
        assertEquals(requestId, first.headers().firstValue("X-Request-Id").orElseThrow());
        assertEquals(1, bankViewAudits(fixture).size());

        var second = send("POST", path(fixture, "destination-snapshots"), null, accountant, null, requestId);
        assertEquals(ORIGINAL_ACCOUNT, success(second, 201).path("accountNumber").asString());
        assertEquals(requestId, second.headers().firstValue("X-Request-Id").orElseThrow());
        var audits = bankViewAudits(fixture);
        assertEquals(2, audits.size());
        for (var row : audits) {
            assertEquals(actor, row.get("actor_account_code"));
            assertEquals(fixture.customerCode(), row.get("subject_account_code"));
            assertEquals(fixture.due().code(), row.get("resource_code"));
            assertEquals(requestId, row.get("request_id"));
            assertEquals(true, row.get("at_matches"));
            assertEquals(true, row.get("metadata_only"));
        }
    }

    /** Audit lỗi sau INSERT phải hoàn tác cả hai bản ghi và trả lỗi chung. */
    @Test
    void auditFailureRollsBackDestinationAndHidesBankAccount() throws Exception {
        var fixture = fixture();
        registerBank(fixture, ORIGINAL_ACCOUNT);
        doAnswer(call -> {
            call.callRealMethod();
            throw new IllegalStateException("Injected failure after bank account view audit.");
        }).when(audit).recordBankAccountView(any());

        var response = send("POST", path(fixture, "destination-snapshots"), null, tokens.accountantToken(clock), null);

        error(response, 500, "INTERNAL_ERROR");
        assertFalse(response.body().contains(ORIGINAL_ACCOUNT));
        assertFalse(response.body().contains("accountNumber"));
        assertTrue(bankViewAudits(fixture).isEmpty());
        assertEquals(0L, jdbc.queryForObject("""
                SELECT count(*) FROM payment.refund_destination_snapshot s
                JOIN payment.refund_due d ON d.id = s.refund_due_id
                WHERE d.booking_code = :booking
                """, Map.of("booking", fixture.due().bookingCode()), Long.class));
    }

    @Test
    void recordsTheDestinationActuallyUsedEvenAfterCustomerChangesBank() throws Exception {
        var fixture = fixture();
        registerBank(fixture, ORIGINAL_ACCOUNT);
        var accountant = tokens.accountantToken(clock);
        var original = prepare(fixture, accountant);
        String reference = reference(original);
        assertEquals(ORIGINAL_ACCOUNT, original.path("accountNumber").asString());
        assertEquals(BigDecimal.valueOf(125), original.path("amount").decimalValue());

        registerBank(fixture, REPLACEMENT_ACCOUNT);
        var latest = prepare(fixture, accountant);
        assertEquals(REPLACEMENT_ACCOUNT, latest.path("accountNumber").asString());
        assertNotEquals(reference, reference(latest));
        String key = random();
        var result = success(complete(fixture, accountant, key, reference), 201);
        assertCompletionShape(result, fixture);
        assertEquals(result, success(complete(fixture, accountant, key, reference), 201));
        error(complete(fixture, accountant, key, reference(latest)), 409, "IDEMPOTENCY_KEY_REUSED");
        error(complete(fixture, accountant, random(), reference), 409, "REFUND_ALREADY_COMPLETED");
        error(send("POST", path(fixture, "destination-snapshots"), null, accountant, null), 409, "REFUND_ALREADY_COMPLETED");
        assertCounts(fixture, 1, 1, 1);

        var destination = SensitiveSql.execute(() -> jdbc.queryForMap("""
                SELECT (r.destination_key_version, r.destination_nonce, r.destination_ciphertext)
                       = (s.destination_key_version, s.destination_nonce, s.destination_ciphertext) AS matches_prepared,
                       r.destination_ciphertext <> b.ciphertext AS differs_from_current,
                       length(r.destination_ciphertext) >= 44
                           AND position(:number IN r.destination_ciphertext) = 0 AS protected
                FROM payment.refund_completion r
                JOIN payment.refund_destination_snapshot s ON s.refund_due_id = r.refund_due_id
                JOIN identity.account a ON a.code = :customer
                JOIN identity.bank_account b ON b.account_id = a.id
                WHERE s.reference = :reference
                """, Map.of("customer", fixture.customerCode(), "reference", UUID.fromString(reference), "number", ORIGINAL_ACCOUNT)));
        assertEquals(Map.of("matches_prepared", true, "differs_from_current", true, "protected", true), destination);
        assertEquals("ACCOUNTANT", jdbc.queryForObject("""
                SELECT actor_role FROM audit.audit_event WHERE action = 'PAYMENT_REFUND_COMPLETED' AND resource_code = :code
                """, Map.of("code", result.path("code").asString()), String.class));
    }

    @Test
    void postgresRejectsWriteOverAPreparedDestination() throws Exception {
        var fixture = fixture();
        registerBank(fixture, ORIGINAL_ACCOUNT);
        var reference = UUID.fromString(reference(prepare(fixture, tokens.accountantToken(clock))));
        var failure = assertThrows(SensitiveSqlFailure.class, () -> SensitiveSql.execute(() -> jdbc.update("""
                UPDATE payment.refund_destination_snapshot SET prepared_at = prepared_at WHERE reference = :reference
                """, Map.of("reference", reference))));
        assertEquals("23514", failure.sqlState());
        assertEquals("chk_payment_ledger_append_only", failure.constraint());
    }

    @Test
    void blocksMissingAccountAndRejectsReferencesFromAnotherRefund() throws Exception {
        var fixture = fixture();
        var accountant = tokens.accountantToken(clock);
        error(send("POST", path(fixture, "destination-snapshots"), null, accountant, null), 422, "BANK_ACCOUNT_REQUIRED");
        String retryKey = random();
        error(complete(fixture, accountant, retryKey, random()), 422, "BANK_ACCOUNT_REQUIRED");
        assertCounts(fixture, 0, 0, 0);

        registerBank(fixture, ORIGINAL_ACCOUNT);
        var other = fixture();
        registerBank(other, ORIGINAL_ACCOUNT);
        var otherReference = reference(prepare(other, accountant));
        error(complete(fixture, accountant, retryKey, otherReference), 400, "INVALID_REQUEST");
        error(complete(fixture, accountant, retryKey, "bad-reference"), 400, "INVALID_REQUEST");
        assertCounts(fixture, 0, 0, 0);
        String ownReference = reference(prepare(fixture, accountant));
        error(complete(fixture, accountant, null, ownReference), 400, "INVALID_REQUEST");
        assertCompletionShape(success(complete(fixture, accountant, retryKey, ownReference), 201), fixture);
    }

    @Test
    void restrictsBankViewingAndCompletionToAccountantAndAdmin() throws Exception {
        var fixture = fixture();
        registerBank(fixture, ORIGINAL_ACCOUNT);
        var admin = tokens.adminToken(clock);
        String reference = reference(prepare(fixture, admin));
        error(complete(fixture, null, random(), reference), 401, "UNAUTHENTICATED");
        for (var token : List.of(tokens.branchStaffToken(clock), tokens.branchManagerToken(clock), fixture.customerToken())) {
            error(send("POST", path(fixture, "destination-snapshots"), null, token, null), 403, "ACCESS_DENIED");
            error(complete(fixture, token, random(), reference), 403, "ACCESS_DENIED");
        }
        error(send("POST", "/api/v1/admin/refunds/TT-2611-ABSENT01/destination-snapshots", null, admin, null),
                404, "REFUND_NOT_FOUND");
        error(send("POST", "/api/v1/admin/refunds/TT-2611-ABSENT01/completions",
                Map.of("destinationReference", reference), admin, random()), 404, "REFUND_NOT_FOUND");
        assertCounts(fixture, 0, 0, 0);
        assertCompletionShape(success(complete(fixture, admin, random(), reference), 201), fixture);
    }

    @Test
    void auditFailureRollsBackCompletionAndAllowsSameKeyRetry() throws Exception {
        var fixture = fixture();
        registerBank(fixture, ORIGINAL_ACCOUNT);
        var accountant = tokens.accountantToken(clock);
        String reference = reference(prepare(fixture, accountant));
        String key = random();
        doAnswer(call -> { call.callRealMethod(); throw new IllegalStateException("Test failure after refund audit."); })
                .when(audit).recordRefundCompletion(any());
        error(complete(fixture, accountant, key, reference), 500, "INTERNAL_ERROR");
        assertCounts(fixture, 0, 0, 0);
        doCallRealMethod().when(audit).recordRefundCompletion(any());
        assertCompletionShape(success(complete(fixture, accountant, key, reference), 201), fixture);
        assertCounts(fixture, 1, 1, 1);
    }

    @Test
    void idempotencyKeyExpiresAtTwentyFourHoursAndIsScopedToCaller() throws Exception {
        var first = fixture();
        var second = fixture();
        var third = fixture();
        for (var fixture : List.of(first, second, third)) registerBank(fixture, ORIGINAL_ACCOUNT);
        var accountant = tokens.accountantToken(clock);
        var admin = tokens.adminToken(clock);
        String key = random();
        String firstRef = reference(prepare(first, accountant));
        String secondRef = reference(prepare(second, accountant));
        String thirdRef = reference(prepare(third, admin));
        success(complete(first, accountant, key, firstRef), 201);
        error(complete(second, accountant, key, secondRef), 409, "IDEMPOTENCY_KEY_REUSED");
        success(complete(third, admin, key, thirdRef), 201);
        when(clock.instant()).thenReturn(NOW.plus(Duration.ofHours(24)));
        success(complete(second, tokens.accountantToken(clock), key, secondRef), 201);
        assertEquals(1L, countCompletions(first));
        assertEquals(1L, countCompletions(second));
        assertEquals(1L, countCompletions(third));
    }

    /** Tất cả nghĩa vụ chưa hoàn vẫn xuất hiện, theo hạn gốc và mã tại thời điểm đọc. */
    @Test
    void refundQueuePagesFrozenDeadlinesAndKeepsOverdueAndMissingBankItems() throws Exception {
        when(clock.instant()).thenReturn(NOW.minus(Duration.ofDays(9)));
        var overdue = fixture();
        assertTrue(overdue.due().dueAt().isBefore(NOW));
        when(clock.instant()).thenReturn(NOW);
        doReturn(new HolidayCalendarRef(LocalDate.of(2026, 11, 29), Set.of())).when(calendars).at(any());
        var first = fixture();
        var second = fixture();
        var completed = fixture();
        assertEquals(first.due().dueAt(), second.due().dueAt());
        assertTrue(first.due().calendarIncomplete());
        registerBank(completed, ORIGINAL_ACCOUNT);
        String accountant = tokens.accountantToken(clock);
        String ref = reference(prepare(completed, accountant));
        success(complete(completed, accountant, random(), ref), 201);

        var items = pendingRefunds(accountant);
        var expected = List.of(overdue.due(), first.due(), second.due()).stream()
                .sorted(Comparator.comparing(RefundDueRef::dueAt).thenComparing(RefundDueRef::code)).toList();
        var expectedCodes = expected.stream().map(RefundDueRef::code).toList();
        assertEquals(expectedCodes, items.keySet().stream().filter(expectedCodes::contains).toList());
        assertFalse(items.containsKey(completed.due().code()));
        for (var due : expected) {
            var item = items.get(due.code());
            assertEquals(Set.of("code", "bookingCode", "branchCode", "amount", "reason", "createdAt", "dueAt",
                    "calendarIncomplete"), Set.copyOf(item.propertyNames()));
            assertEquals(due.bookingCode(), item.path("bookingCode").asString());
            assertEquals(due.amount(), item.path("amount").decimalValue());
            assertEquals(due.reason(), item.path("reason").asString());
            assertEquals(due.dueAt(), Instant.parse(item.path("dueAt").asString()));
            assertEquals(due.calendarIncomplete(), item.path("calendarIncomplete").booleanValue());
        }
        error(send("POST", path(first, "destination-snapshots"), null, accountant, null), 422, "BANK_ACCOUNT_REQUIRED");
    }

    private Map<String, JsonNode> pendingRefunds(String token) throws Exception {
        var items = new LinkedHashMap<String, JsonNode>();
        String cursor = null;
        for (int pageNumber = 0; pageNumber < 200; pageNumber++) {
            var page = success(send("GET", "/api/v1/admin/refunds/pending?limit=1" + (cursor == null ? "" : "&cursor=" + cursor),
                    null, token, null), 200);
            assertEquals(Set.of("items", "hasMore", "nextCursor"), Set.copyOf(page.propertyNames()));
            assertTrue(page.path("items").size() <= 1);
            for (var item : page.path("items")) {
                assertNull(items.putIfAbsent(item.path("code").asString(), item), "Duplicate refund across pages.");
            }
            if (!page.path("hasMore").booleanValue()) {
                assertTrue(page.path("nextCursor").isNull());
                return items;
            }
            var next = page.path("nextCursor").asString();
            assertFalse(next.isBlank());
            assertNotEquals(cursor, next);
            cursor = next;
        }
        return fail("Pending refund cursor did not reach the last page.");
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void concurrentCompletionsUseOneLedgerEntryAndOneAudit(boolean sameKey) throws Exception {
        var fixture = fixture();
        registerBank(fixture, ORIGINAL_ACCOUNT);
        String accountant = tokens.accountantToken(clock);
        String reference = reference(prepare(fixture, accountant));
        String key = random();
        var barrier = new CyclicBarrier(2);
        var pids = new ConcurrentSkipListSet<Integer>();
        WriteRefundCompletionPort target = AopTestUtils.getUltimateTargetObject(writes);
        if (sameKey) {
            doAnswer(call -> {
                synchronize(barrier, pids);
                return call.callRealMethod();
            }).when(target).claim(any());
        } else {
            doAnswer(call -> {
                synchronize(barrier, pids);
                return call.callRealMethod();
            }).when(target).insert(any());
        }
        String otherActor = sameKey ? accountant : tokens.adminToken(clock);
        var replies = race(() -> complete(fixture, accountant, key, reference),
                () -> complete(fixture, otherActor, sameKey ? key : random(), reference));
        assertEquals(2, pids.size());
        if (sameKey) {
            assertEquals(success(replies.getFirst(), 201), success(replies.getLast(), 201));
        } else {
            assertEquals(List.of(201, 409), replies.stream().map(HttpResponse::statusCode).sorted().toList());
            error(replies.stream().filter(response -> response.statusCode() == 409).findFirst().orElseThrow(),
                    409, "REFUND_ALREADY_COMPLETED");
        }
        assertCounts(fixture, 1, 1, 1);
    }

    private void synchronize(CyclicBarrier barrier, Set<Integer> pids) throws Exception {
        pids.add(jdbc.getJdbcTemplate().queryForObject("SELECT pg_backend_pid()", Integer.class));
        barrier.await(10, TimeUnit.SECONDS);
    }

    private static <T> List<T> race(Callable<T> first, Callable<T> second) throws Exception {
        try (var threads = Executors.newFixedThreadPool(2)) {
            var a = threads.submit(first);
            var b = threads.submit(second);
            return List.of(a.get(25, TimeUnit.SECONDS), b.get(25, TimeUnit.SECONDS));
        }
    }

    private Fixture fixture() throws Exception {
        var customer = tokens.newCustomerToken(clock);
        var customerCode = success(send("GET", "/api/v1/client/accounts/me", null, customer, null), 200).path("code").asString();
        var booking = "DT-2611-" + random().substring(0, 6).toUpperCase(Locale.ROOT);
        var scopeCaller = new CallerRef("TK-ACTOR1", Set.of("ACCOUNTANT"), null);
        try (var scope = ServiceCallerTestScope.open(scopeCaller)) {
            var due = new TransactionTemplate(transactions).execute(status -> {
                var receipt = receipts.record(new ReceiptRecording(booking, customerCode, "CN-BRANCH", "LOCAL-BANK",
                        "LOCAL-COMPANY", BigDecimal.valueOf(125), random(), null, random(), random())).receipt();
                return refunds.allocateReceipt(receipt.code(), BigDecimal.valueOf(500), true).refund().orElseThrow();
            });
            return new Fixture(customer, customerCode, due);
        }
    }

    private void registerBank(Fixture fixture, String number) throws Exception {
        success(send("PUT", BANK_PATH, Map.of("bankCode", "LOCAL-BANK", "accountNumber", number,
                "accountHolder", "LOCAL FIXTURE CUSTOMER"), fixture.customerToken(), null), 200);
    }

    private JsonNode prepare(Fixture fixture, String token) throws Exception {
        var data = success(send("POST", path(fixture, "destination-snapshots"), null, token, null), 201);
        assertEquals(Set.of("destinationReference", "refundCode", "amount", "bankCode", "accountNumber", "accountHolder"),
                Set.copyOf(data.propertyNames()));
        assertEquals(fixture.due().code(), data.path("refundCode").asString());
        return data;
    }

    private HttpResponse<String> complete(Fixture fixture, String token, String key, String reference) throws Exception {
        return send("POST", path(fixture, "completions"), Map.of("destinationReference", reference), token, key);
    }

    private static String path(Fixture fixture, String resource) {
        return "/api/v1/admin/refunds/" + fixture.due().code() + "/" + resource;
    }

    private HttpResponse<String> send(String method, String path, Object body, String token, String key) throws Exception {
        return send(method, path, body, token, key, null);
    }

    private HttpResponse<String> send(String method, String path, Object body, String token, String key,
            String requestId) throws Exception {
        var builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path)).timeout(Duration.ofSeconds(20))
                .header("Accept", "application/json").header("Content-Type", "application/json")
                .header("X-Client-Platform", "web").header("X-Client-Version", "0.0.1");
        if (token != null) builder.header("Authorization", "Bearer " + token);
        if (key != null) builder.header("Idempotency-Key", key);
        if (requestId != null) builder.header("X-Request-Id", requestId);
        return HTTP.send(builder.method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body))).build(), HttpResponse.BodyHandlers.ofString());
    }

    private JsonNode envelope(HttpResponse<String> response, int status) {
        assertEquals(status, response.statusCode());
        assertTrue(response.headers().firstValue("X-Request-Id").orElse("").matches("[A-Za-z0-9-]{1,64}"));
        assertTrue(response.headers().firstValue("Cache-Control").orElse("").contains("no-store"));
        return mapper.readTree(response.body());
    }

    private JsonNode success(HttpResponse<String> response, int status) {
        var envelope = envelope(response, status);
        assertTrue(envelope.path("success").booleanValue());
        assertTrue(envelope.path("error").isNull());
        return envelope.path("data");
    }

    private void error(HttpResponse<String> response, int status, String code) {
        var envelope = envelope(response, status);
        assertFalse(envelope.path("success").booleanValue());
        assertTrue(envelope.path("data").isNull());
        assertEquals(code, envelope.path("error").path("code").asString());
    }

    private static void assertCompletionShape(JsonNode data, Fixture fixture) {
        assertEquals(Set.of("code", "refundCode", "amount", "completedAt", "status"), Set.copyOf(data.propertyNames()));
        assertTrue(data.path("code").asString().matches("TT-[0-9]{4}-[A-Z0-9]{8}"));
        assertEquals(fixture.due().code(), data.path("refundCode").asString());
        assertEquals(fixture.due().amount(), data.path("amount").decimalValue());
        assertEquals(NOW, Instant.parse(data.path("completedAt").asString()));
        assertEquals("COMPLETED", data.path("status").asString());
    }

    private long countCompletions(Fixture fixture) {
        return jdbc.queryForObject("""
                SELECT count(*) FROM payment.refund_completion r
                JOIN payment.refund_due d ON d.id = r.refund_due_id
                WHERE d.booking_code = :booking
                """, Map.of("booking", fixture.due().bookingCode()), Long.class);
    }

    /** Đọc từ kết nối của test sau khi HTTP đã trả, kiểm cả thời điểm và cột ngoài phạm vi audit. */
    private List<Map<String, Object>> bankViewAudits(Fixture fixture) {
        return jdbc.queryForList("""
                SELECT actor_account_code, subject_account_code, resource_code, request_id,
                       occurred_at = :at AS at_matches,
                       booking_code IS NULL AND amount IS NULL AND actor_role IS NULL
                           AND acting_for_role IS NULL AND override_reason IS NULL AS metadata_only
                FROM audit.audit_event
                WHERE action = 'BANK_ACCOUNT_VIEWED' AND resource_code = :refund
                """, Map.of("refund", fixture.due().code(), "at", OffsetDateTime.ofInstant(NOW, ZoneOffset.UTC)));
    }

    private void assertCounts(Fixture fixture, long completed, long audits, long keys) {
        var parameters = Map.of("booking", fixture.due().bookingCode());
        assertEquals(completed, countCompletions(fixture));
        assertEquals(audits, jdbc.queryForObject("""
                SELECT count(*) FROM audit.audit_event
                WHERE booking_code = :booking AND action = 'PAYMENT_REFUND_COMPLETED'
                """, parameters, Long.class));
        assertEquals(keys, jdbc.queryForObject("""
                SELECT count(*) FROM payment.refund_completion_idempotency i
                JOIN payment.refund_due d ON d.id = i.refund_due_id WHERE d.booking_code = :booking
                """, parameters, Long.class));
    }

    private static String reference(JsonNode data) { return data.path("destinationReference").asString(); }
    private static String random() { return UUID.randomUUID().toString(); }
    private record Fixture(String customerToken, String customerCode, RefundDueRef due) {
        @Override public String toString() { return "RefundFixture[REDACTED]"; }
    }
}
