package com.carrental.booking.adapter.in.rest.client;

import com.carrental.PostgresTestConfiguration;
import com.carrental.booking.application.port.out.ReadBookingPort;
import com.carrental.booking.adapter.out.persistence.BookingListTestFixture;
import com.carrental.identity.adapter.out.persistence.BookingEligibilityTestFixture;
import com.carrental.identity.config.HttpIdentityTestConfiguration;
import com.carrental.identity.config.HttpIdentityTestConfiguration.TestJwtIssuer;
import com.carrental.shared.sql.SqlLoader;
import com.carrental.vehicle.application.port.out.ReadVehiclePort;
import com.carrental.vehicle.api.VehicleDisplayDirectory;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.http.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;

/**
 * HTTP/JWT thật → pricing/identity/rental/vehicle → booking/availability → PostgreSQL thật.
 * Đồng hồ được thay; một test đổi nguồn hướng dẫn chuyển khoản để kiểm bản sao bất biến.
 * Metadata giấy tờ dùng fixture giả đã xác minh, không mock cổng điều kiện thuê.
 * Không có transaction bao ngoài test, mọi assertion đọc sau khi request đã commit/rollback.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "car-rental.availability.hold-duration=PT37M")
@Import({PostgresTestConfiguration.class, HttpIdentityTestConfiguration.class,
        BookingEligibilityTestFixture.class, BookingListTestFixture.class, BookingApiIntegrationTest.ApiConfiguration.class})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class BookingApiIntegrationTest {
    private static final String PATH = "/api/v1/client/bookings";
    private static final String DEPOSIT_QUEUE = "/api/v1/admin/bookings/pending-deposits";
    private static final String REFUND_QUEUE = "/api/v1/admin/refunds/pending";
    private static final Instant NOW = Instant.parse("2026-11-10T03:00:00Z");
    @LocalServerPort private int port;
    @Autowired @Qualifier("bookingApiHttpClient") private HttpClient client;
    @Autowired private TestJwtIssuer tokens;
    @Autowired private ObjectMapper mapper;
    @Autowired private BookingEligibilityTestFixture documents;
    @Autowired private BookingListTestFixture bookingLists;
    @Autowired private ReadBookingPort reads;
    @Autowired private ReadVehiclePort vehicles;
    @Autowired private NamedParameterJdbcTemplate jdbc;
    @Autowired private SqlLoader sql;
    @MockitoSpyBean private VehicleDisplayDirectory vehicleDisplay;
    @org.springframework.test.context.bean.override.mockito.MockitoSpyBean
    private com.carrental.payment.application.port.out.PaymentGateway paymentGateway;
    @MockitoBean(name = "applicationClock") private Clock clock;

    /** Mọi module dùng cùng mốc, để hạn báo giá/giữ chỗ và JWT không lệch nhau. */
    @BeforeEach
    void setUp() {
        when(clock.instant()).thenReturn(NOW);
        when(clock.getZone()).thenReturn(ZoneId.of("Asia/Ho_Chi_Minh"));
    }

    /** BR-122/201: giá từ báo giá, cọc trên tổng gồm bảo hiểm; body giả không đổi chủ/giá/hạn. */
    @ParameterizedTest @ValueSource(strings = {"DAILY", "HOURLY"})
    void createsReadsAndReplaysFrozenBooking(String rentalType) throws Exception {
        var owner = customer(true, "B", "2025-01-01");
        var quote = quote(owner, vehicle(5), rentalType);
        String key = UUID.randomUUID().toString();
        var body = new LinkedHashMap<String, Object>();
        body.put("quoteCode", quote.path("code").asString());
        body.put("customerAccountCode", "TK-FAKE01"); body.put("totalAmount", 1);
        body.put("deposit", 0); body.put("holdExpiresAt", "2099-01-01T00:00:00Z");
        var createdResponse = send("POST", PATH, body, owner.token(), key);
        var created = bookingSuccess(createdResponse, 201);
        String code = created.path("code").asString();
        assertDisplay(created, created.path("vehicleCode").asString(), created.path("branchCode").asString());
        assertEquals(PATH + "/" + code, createdResponse.headers().firstValue("Location").orElseThrow());
        assertEquals(quote.path("code"), created.path("quoteCode"));
        for (String field : List.of("vehicleCode", "startAt", "endAt", "rentalType", "driveMode", "pickupMethod",
                "lines", "rentalAmount", "insuranceFee", "totalAmount")) assertEquals(quote.path(field), created.path(field), field);
        long total = quote.path("totalAmount").longValue();
        long deposit = BigDecimal.valueOf(total).multiply(new BigDecimal("0.30"))
                .setScale(-3, RoundingMode.HALF_UP).longValueExact();
        assertEquals(deposit, created.path("deposit").longValue());
        var transfer = created.path("depositTransfer");
        assertEquals(Set.of("bankCode", "accountNumber", "accountHolder", "amount", "content"), Set.copyOf(transfer.propertyNames()));
        assertEquals("LOCAL-TEST-BANK", transfer.path("bankCode").asString());
        assertEquals("0000123456", transfer.path("accountNumber").asString());
        assertEquals("LOCAL TEST COMPANY", transfer.path("accountHolder").asString());
        assertEquals(deposit, transfer.path("amount").longValue());
        assertEquals(code, transfer.path("content").asString());
        assertEquals(total - deposit, created.path("balance").longValue());
        assertEquals(0, created.path("depositRatio").decimalValue().compareTo(new BigDecimal("0.30")));
        assertEquals("PENDING_PAYMENT", created.path("status").asString());
        assertEquals(NOW.plusSeconds(2220), Instant.parse(created.path("holdExpiresAt").asString()));
        assertEquals(created, bookingSuccess(send("GET", PATH + "/" + code, null, owner.token(), null), 200));
        var listed = pageSuccess(send("GET", PATH, null, owner.token(), null));
        assertEquals(1, listed.path("items").size());
        var summary = listed.path("items").get(0);
        for (String field : summary.propertyNames()) assertEquals(created.path(field), summary.path(field), field);
        assertFalse(listed.path("hasMore").booleanValue());
        assertTrue(listed.path("nextCursor").isNull());
        var replay = send("POST", PATH, Map.of("quoteCode", quote.path("code").asString()), owner.token(), key);
        assertEquals(created, bookingSuccess(replay, 201));
        assertEquals(createdResponse.headers().firstValue("Location"), replay.headers().firstValue("Location"));
        var stored = reads.loadOwned(code, owner.code()).orElseThrow();
        assertEquals(created.path("branchCode").asString(), stored.branchCode());
        assertEquals(owner.code(), stored.customerAccountCode());
        assertCounts(owner, stored.vehicleCode(), 1, 1);
    }

    /** Lỗi dữ liệu hiển thị xảy ra sau commit, nên cùng key vẫn phát lại đúng một đơn và một hold. */
    @Test
    void replaysCommittedBookingWhenFirstDisplayLookupFails() throws Exception {
        var owner = customer(true, "B", "2025-01-01");
        String vehicle = vehicle(5);
        var quote = quote(owner, vehicle, "DAILY");
        String key = UUID.randomUUID().toString();
        doAnswer(invocation -> {
            assertFalse(TransactionSynchronizationManager.isActualTransactionActive(),
                    "Display lookup must start after the booking transaction commits.");
            var committed = reads.searchOwned(owner.code(), null, 2);
            assertEquals(1, committed.size(), "The booking must be visible before the display lookup.");
            throw new IllegalStateException("Simulated post-commit display failure.");
        }).doCallRealMethod().when(vehicleDisplay).findByCodes(Set.of(vehicle));

        error(create(owner, quote, key), 500, "INTERNAL_ERROR");
        var committed = reads.searchOwned(owner.code(), null, 2);
        assertEquals(1, committed.size());
        var replay = bookingSuccess(create(owner, quote, key), 201);
        assertEquals(committed.getFirst().code(), replay.path("code").asString());
        assertDisplay(replay, vehicle, committed.getFirst().branchCode());
        assertCounts(owner, vehicle, 1, 1);
    }

    /** Báo giá theo chi nhánh hiện gắn với xe, đơn theo chi nhánh đã ghi, còn tiền và hạn giữ nguyên. */
    @Test
    void displayReflectsCurrentCatalogWithoutChangingBookingSnapshot() throws Exception {
        var owner = customer(true, "B", "2025-01-01");
        String vehicle = vehicle(5);
        var quote = quote(owner, vehicle, "DAILY");
        var created = bookingSuccess(create(owner, quote, UUID.randomUUID().toString()), 201);
        String code = created.path("code").asString();
        String originalBranch = created.path("branchCode").asString();
        assertDisplay(created, vehicle, originalBranch);
        assertEquals(created.path("vehicle"), quote.path("vehicle"));
        assertEquals(created.path("branch"), quote.path("branch"));

        String newBranch = success(send("POST", "/api/v1/admin/branches", Map.of(
                "latitude", 10.77, "longitude", 106.67, "name", "New pickup branch", "address", "New pickup address"),
                tokens.adminToken(clock), null), 201).path("code").asString();
        long newBranchId = jdbc.queryForObject(sql.load("sql/booking/read_branch_id_for_display_test.sql"),
                Map.of("code", newBranch), Long.class);
        assertEquals(1, jdbc.update(sql.load("sql/booking/update_vehicle_display_for_test.sql"),
                Map.of("code", vehicle, "model", "Updated model", "branchId", newBranchId)));
        assertEquals(1, jdbc.update(sql.load("sql/booking/update_branch_display_for_test.sql"),
                Map.of("code", originalBranch, "name", "Updated branch", "address", "Updated address")));

        var read = bookingSuccess(send("GET", PATH + "/" + code, null, owner.token(), null), 200);
        assertDisplay(read, vehicle, originalBranch);
        assertEquals("Updated model", read.path("vehicle").path("model").asString());
        assertEquals("Updated branch", read.path("branch").path("name").asString());
        assertEquals("Updated address", read.path("branch").path("address").asString());
        for (String field : List.of("lines", "totalAmount", "deposit", "balance", "holdExpiresAt", "depositTransfer")) {
            assertEquals(created.path(field), read.path(field), field);
        }
        var item = pageSuccess(send("GET", PATH, null, owner.token(), null)).path("items").get(0);
        assertEquals(read.path("vehicle"), item.path("vehicle"));
        assertEquals(read.path("branch"), item.path("branch"));

        var updatedQuote = success(send("GET", "/api/v1/client/quotes/" + quote.path("code").asString(),
                null, owner.token(), null), 200);
        assertEquals(read.path("vehicle"), updatedQuote.path("vehicle"));
        assertEquals(newBranch, updatedQuote.path("branch").path("code").asString());
        assertEquals("New pickup address", updatedQuote.path("branch").path("address").asString());
        assertEquals(quote.path("totalAmount"), updatedQuote.path("totalAmount"));
        assertEquals(quote.path("expiresAt"), updatedQuote.path("expiresAt"));
    }

    /** BR-808/R12: trả đúng các trường hiển thị, không có ID hoặc loại sở hữu. */
    private void assertDisplay(JsonNode data, String vehicleCode, String branchCode) {
        assertEquals(Set.of("code", "make", "model"), Set.copyOf(data.path("vehicle").propertyNames()));
        assertEquals(vehicleCode, data.path("vehicle").path("code").asString());
        assertEquals(Set.of("code", "name", "address"), Set.copyOf(data.path("branch").propertyNames()));
        assertEquals(branchCode, data.path("branch").path("code").asString());
    }

    /** BR-240/ADR-0014: đổi nguồn chỉ áp đơn mới; GET, huỷ và replay dùng nguyên snapshot. */
    @Test
    void companyBankChangeDoesNotRewriteExistingBookingOrReplay() throws Exception {
        var owner = customer(true, "B", "2025-01-01");
        var quote = quote(owner, vehicle(5), "DAILY");
        String key = UUID.randomUUID().toString();
        var created = bookingSuccess(create(owner, quote, key), 201);
        var newer = new com.carrental.payment.domain.DepositPaymentTerms("LOCAL-OTHER-BANK", "0000999999", "OTHER LOCAL COMPANY", Duration.ofHours(17));
        org.mockito.Mockito.doReturn(newer).when(paymentGateway).depositTerms();
        org.mockito.Mockito.clearInvocations(paymentGateway);
        String code = created.path("code").asString();
        assertEquals(created, bookingSuccess(send("GET", PATH + "/" + code, null, owner.token(), null), 200));
        assertEquals(created, bookingSuccess(create(owner, quote, key), 201));
        var cancelled = bookingSuccess(send("POST", PATH + "/" + code + "/cancel", null, owner.token(), null), 200);
        assertEquals(created.path("depositTransfer"), cancelled.path("depositTransfer"));
        assertEquals(created, bookingSuccess(create(owner, quote, key), 201));
        org.mockito.Mockito.verifyNoInteractions(paymentGateway);
        var other = customer(true, "B", "2025-01-01");
        var next = bookingSuccess(create(other, quote(other, vehicle(5), "DAILY"), UUID.randomUUID().toString()), 201);
        assertEquals("0000999999", next.path("depositTransfer").path("accountNumber").asString());
        assertEquals(Duration.ofHours(17), reads.loadOwned(next.path("code").asString(), other.code()).orElseThrow()
                .paymentTerms().orElseThrow().declaredHoldDuration());
    }

    /** security-guideline §2: mã có thật nhưng sai chủ không lộ snapshot hoặc sự tồn tại. */
    @Test
    void hidesBookingAndQuoteFromAnotherCustomer() throws Exception {
        var owner = customer(true, "B", "2025-01-01");
        var other = customer(false, "B", "2025-01-01");
        var quote = quote(owner, vehicle(5), "DAILY");
        var created = bookingSuccess(create(owner, quote, UUID.randomUUID().toString()), 201);
        var hidden = send("GET", PATH + "/" + created.path("code").asString(), null, other.token(), null);
        var missing = send("GET", PATH + "/DT-2611-MISS99", null, other.token(), null);
        error(hidden, 404, "BOOKING_NOT_FOUND"); error(missing, 404, "BOOKING_NOT_FOUND");
        assertEquals(mapper.readTree(missing.body()), mapper.readTree(hidden.body()));
        error(create(other, quote, UUID.randomUUID().toString()), 404, "QUOTE_NOT_FOUND");
        assertCounts(other, quote.path("vehicleCode").asString(), 0, 1);
    }

    /** api-guideline §5 và BR-131: phân biệt key khác nội dung với đơn chờ thứ hai của cùng khách. */
    @Test
    void distinguishesReusedKeyAndSecondPendingBooking() throws Exception {
        var owner = customer(true, "B", "2025-01-01");
        var first = quote(owner, vehicle(5), "DAILY");
        var second = quote(owner, vehicle(5), "DAILY");
        String key = UUID.randomUUID().toString();
        bookingSuccess(create(owner, first, key), 201);
        error(create(owner, second, key), 409, "IDEMPOTENCY_KEY_REUSED");
        error(create(owner, second, UUID.randomUUID().toString()), 409, "BOOKING_PENDING_PAYMENT_EXISTS");
        assertCounts(owner, second.path("vehicleCode").asString(), 1, 0);
    }

    /** BR-104: báo giá không giữ xe; khách thứ hai gặp hold thật phải nhận 409 và không để key/đơn mồ côi. */
    @Test
    void returnsVehicleNotAvailableForOccupiedVehicle() throws Exception {
        var first = customer(true, "B", "2025-01-01");
        var second = customer(true, "B", "2025-01-01");
        String vehicle = vehicle(5);
        var firstQuote = quote(first, vehicle, "DAILY");
        var secondQuote = quote(second, vehicle, "DAILY");
        bookingSuccess(create(first, firstQuote, UUID.randomUUID().toString()), 201);
        error(create(second, secondQuote, UUID.randomUUID().toString()), 409, "VEHICLE_NOT_AVAILABLE");
        assertCounts(second, vehicle, 0, 1);
    }

    /** BR-106/128: HTTP gọi cổng giấy tờ thật, không chỉ kiểm có token CUSTOMER. */
    @ParameterizedTest
    @CsvSource({"false,B,2025-01-01,5,403,IDENTITY_CARD_NOT_VERIFIED",
            "true,B1,2025-01-01,5,422,DRIVER_LICENSE_CLASS_NOT_SUPPORTED",
            "true,B,2025-01-01,16,422,DRIVER_LICENSE_NOT_SUITABLE_FOR_VEHICLE"})
    void rejectsIneligibleDocuments(boolean verified, String licenseClass, String issuedOn, int seats,
            int status, String errorCode) throws Exception {
        var owner = customer(verified, licenseClass, issuedOn);
        String vehicle = vehicle(seats);
        var quote = quote(owner, vehicle, "DAILY");
        error(create(owner, quote, UUID.randomUUID().toString()), status, errorCode);
        assertCounts(owner, vehicle, 0, 0);
    }

    /** BR-128: B1 cũ còn được thuê ô tô; API booking phải dùng ngày cấp của GPLX active. */
    @Test
    void acceptsLegacyB1ForCar() throws Exception {
        var owner = customer(true, "B1", "2024-12-31");
        bookingSuccess(create(owner, quote(owner, vehicle(5), "DAILY"), UUID.randomUUID().toString()), 201);
    }

    /** BR-122: đúng biên 15 phút từ chối báo giá mới, nhưng phát lại và GET đơn cũ vẫn hợp lệ. */
    @Test
    void expiredQuoteDoesNotPreventReplayOrRead() throws Exception {
        String token = tokens.customerToken(clock);
        String code = success(send("GET", "/api/v1/client/accounts/me", null, token, null), 200).path("code").asString();
        documents.verified(code, "B", "2025-01-01");
        var owner = new Customer(token, code);
        var quote = quote(owner, vehicle(5), "DAILY");
        String key = UUID.randomUUID().toString();
        var created = bookingSuccess(create(owner, quote, key), 201);
        when(clock.instant()).thenReturn(NOW.plusSeconds(900));
        var refreshed = new Customer(tokens.customerToken(clock), code);
        error(create(refreshed, quote, UUID.randomUUID().toString()), 422, "QUOTE_EXPIRED");
        assertEquals(created, bookingSuccess(create(refreshed, quote, key), 201));
        assertEquals(created, bookingSuccess(send("GET", PATH + "/" + created.path("code").asString(),
                null, refreshed.token(), null), 200));
    }

    /** Hai request HTTP cùng key trả cùng tài nguyên sau commit, không tạo hai hold. */
    @Test
    void concurrentHttpReplayCreatesOneBooking() throws Exception {
        var owner = customer(true, "B", "2025-01-01");
        var quote = quote(owner, vehicle(5), "DAILY");
        String key = UUID.randomUUID().toString();
        var barrier = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            Callable<HttpResponse<String>> action = () -> { barrier.await(10, TimeUnit.SECONDS); return create(owner, quote, key); };
            var first = pool.submit(action);
            var second = pool.submit(action);
            assertEquals(bookingSuccess(first.get(20, TimeUnit.SECONDS), 201), bookingSuccess(second.get(20, TimeUnit.SECONDS), 201));
        }
        assertCounts(owner, quote.path("vehicleCode").asString(), 1, 1);
    }

    /** Cả POST và GET cần CUSTOMER; token ADMIN thuần không thay được chủ. */
    @ParameterizedTest @CsvSource({"GET,missing,401,UNAUTHENTICATED", "POST,missing,401,UNAUTHENTICATED",
            "GET,admin,403,ACCESS_DENIED", "POST,admin,403,ACCESS_DENIED"})
    void requiresCustomer(String method, String identity, int status, String code) throws Exception {
        error(send(method, method.equals("GET") ? PATH + "/missing" : PATH,
                method.equals("POST") ? Map.of("quoteCode", "BG-2611-TEST01") : null,
                identity.equals("admin") ? tokens.adminToken(clock) : null, UUID.randomUUID().toString()), status, code);
    }

    /** Header bắt buộc và payload thiếu/sai đều 400 trước khi ghi dữ liệu. */
    @Test
    void rejectsMissingKeyAndInvalidPayload() throws Exception {
        var owner = customer(false, "B", "2025-01-01");
        error(send("POST", PATH, Map.of("quoteCode", "BG-2611-TEST01"), owner.token(), null), 400, "INVALID_REQUEST");
        error(send("POST", PATH, Map.of("quoteCode", "BG-2611-TEST01"), owner.token(), " "), 400, "INVALID_REQUEST");
        for (Object body : List.of(Map.of(), Map.of("quoteCode", ""), Map.of("quoteCode", "bad-code"))) {
            error(send("POST", PATH, body, owner.token(), "input-test"), 400, "INVALID_REQUEST");
        }
        error(send("POST", PATH, null, owner.token(), "input-test"), 400, "INVALID_REQUEST");
    }

    /** HTTP thật nối trang theo mã, giữ snapshot và không lộ chủ khác dù có nhiều đơn cùng mốc. */
    @Test
    void paginatesOwnedHistoryThroughHttp() throws Exception {
        var owner = customer(false, "B", "2025-01-01");
        var other = customer(false, "B", "2025-01-01");
        var at = NOW.minusSeconds(86400).plusNanos(123456000);
        String oldest = bookingLists.cancelled(owner.code(), at.minusSeconds(1));
        String middle = bookingLists.cancelled(owner.code(), at);
        String newest = bookingLists.cancelled(owner.code(), at);
        bookingLists.cancelled(other.code(), NOW);
        var first = pageSuccess(send("GET", PATH + "?limit=2", null, owner.token(), null));
        assertEquals(List.of(newest, middle), pageCodes(first));
        assertTrue(first.path("hasMore").booleanValue());
        String cursor = first.path("nextCursor").asString();
        // Dữ liệu mới trước cursor chỉ xuất hiện khi tải lại trang đầu, không đẩy lặp hàng cũ.
        bookingLists.cancelled(owner.code(), NOW);
        var last = pageSuccess(send("GET", PATH + "?limit=1&cursor=" + cursor, null, owner.token(), null));
        assertEquals(List.of(oldest), pageCodes(last));
        assertFalse(last.path("hasMore").booleanValue());
        assertTrue(last.path("nextCursor").isNull());
        var item = first.path("items").get(0);
        assertTrue(item.path("vehicle").isNull());
        assertTrue(item.path("branch").isNull());
        assertEquals("CANCELLED", item.path("status").asString());
        assertEquals(at, Instant.parse(item.path("createdAt").asString()));
        assertEquals(1_100_000L, item.path("totalAmount").longValue());
        assertEquals(330_000L, item.path("deposit").longValue());
        assertEquals(770_000L, item.path("balance").longValue());
        error(send("GET", PATH + "?cursor=" + cursor, null, other.token(), null), 400, "INVALID_REQUEST");
        byte[] oldVersion = Base64.getUrlDecoder().decode(cursor);
        oldVersion[0] = 0;
        error(send("GET", PATH + "?cursor=" + Base64.getUrlEncoder().withoutPadding().encodeToString(oldVersion),
                null, owner.token(), null), 400, "INVALID_REQUEST");
    }

    /** Giới hạn mặc định thực sự là 20 ở HTTP; 100 hợp lệ và không trả metadata tổng giả. */
    @Test
    void appliesDefaultLimitAndAcceptsMaximumThroughHttp() throws Exception {
        var owner = customer(false, "B", "2025-01-01");
        for (int i = 0; i < 21; i++) bookingLists.cancelled(owner.code(), NOW.minusSeconds(i));
        var first = pageSuccess(send("GET", PATH, null, owner.token(), null));
        assertEquals(20, first.path("items").size());
        assertTrue(first.path("hasMore").booleanValue());
        var all = pageSuccess(send("GET", PATH + "?limit=100", null, owner.token(), null));
        assertEquals(21, all.path("items").size());
        assertFalse(all.path("hasMore").booleanValue());
    }

    /** Không bắt khách có giấy tờ hoặc có đơn mới được đọc trang rỗng của chính mình. */
    @Test
    void returnsEmptyHistoryWithoutVerifiedDocuments() throws Exception {
        var owner = customer(false, "B", "2025-01-01");
        var page = pageSuccess(send("GET", PATH, null, owner.token(), null));
        assertTrue(page.path("items").isEmpty());
        assertFalse(page.path("hasMore").booleanValue());
        assertTrue(page.path("nextCursor").isNull());
    }

    /** Không âm thầm bỏ bộ lọc lạ, chọn một giá trị trong tham số lặp hoặc cắt limit quá lớn. */
    @ParameterizedTest
    @ValueSource(strings = {"limit=0", "limit=-1", "limit=101", "limit=2147483648", "limit=abc", "limit=1.5",
            "limit=", "limit=%20", "limit=1&limit=2", "cursor=", "cursor=%20", "cursor=broken",
            "cursor=one&cursor=two", "customerAccountCode=TK-OTHER1", "status=CANCELLED"})
    void rejectsInvalidListParameters(String query) throws Exception {
        var owner = customer(false, "B", "2025-01-01");
        error(send("GET", PATH + "?" + query, null, owner.token(), null), 400, "INVALID_REQUEST");
    }

    /** Namespace danh sách dùng cùng bảo vệ JWT/CUSTOMER như đọc chi tiết. */
    @Test
    void rejectsUnauthenticatedAndStaffListRequests() throws Exception {
        error(send("GET", PATH, null, null, null), 401, "UNAUTHENTICATED");
        for (String token : List.of(tokens.adminToken(clock), tokens.branchStaffToken(clock), tokens.documentVerifierToken(clock))) {
            error(send("GET", PATH, null, token, null), 403, "ACCESS_DENIED");
        }
    }

    /** Huỷ HTTP không cần body/key, giữ snapshot; GET đọc trạng thái mới còn phát lại POST giữ kết quả đầu. */
    @ParameterizedTest @ValueSource(strings = {"DAILY", "HOURLY"})
    void cancelsOwnedBookingAndPreservesCreationReplay(String rentalType) throws Exception {
        var owner = customer(true, "B", "2025-01-01");
        String vehicle = vehicle(5);
        var quote = quote(owner, vehicle, rentalType);
        String key = UUID.randomUUID().toString();
        var created = bookingSuccess(create(owner, quote, key), 201);
        String code = created.path("code").asString();
        when(clock.instant()).thenReturn(NOW.plusSeconds(60));
        var cancelled = bookingSuccess(send("POST", PATH + "/" + code + "/cancel", null, owner.token(), null), 200);
        assertEquals("CANCELLED", cancelled.path("status").asString());
        assertEquals(NOW.plusSeconds(60), Instant.parse(cancelled.path("statusChangedAt").asString()));
        for (String field : created.propertyNames()) {
            if (!Set.of("status", "statusChangedAt").contains(field)) assertEquals(created.path(field), cancelled.path(field), field);
        }
        assertEquals(cancelled, bookingSuccess(send("GET", PATH + "/" + code, null, owner.token(), null), 200));
        assertEquals(created, bookingSuccess(create(owner, quote, key), 201));
        error(send("POST", PATH + "/" + code + "/cancel", null, owner.token(), null), 422, "BOOKING_INVALID_STATUS_TRANSITION");
        var state = cancellationState(code);
        assertEquals("CANCELLED", state.get("booking_status"));
        assertEquals("RELEASED", state.get("reservation_status"));
        assertEquals(2L, state.get("history_count"));
        assertEquals("CUSTOMER_CANCELLED", state.get("reason"));
        assertEquals(owner.code(), state.get("actor_account_code"));
        // Đặt lại cùng xe/khoảng bằng key mới chứng minh chỗ và hạn mức BR-131 đã được nhả.
        var replacement = bookingSuccess(create(owner, quote, UUID.randomUUID().toString()), 201);
        assertNotEquals(code, replacement.path("code").asString());
    }

    /** Đổi mã trên URL không huỷ được đơn khách khác và không lộ việc đơn đó có tồn tại. */
    @Test
    void hidesCancellationFromAnotherCustomer() throws Exception {
        var owner = customer(true, "B", "2025-01-01");
        var other = customer(false, "B", "2025-01-01");
        var created = bookingSuccess(create(owner, quote(owner, vehicle(5), "DAILY"), UUID.randomUUID().toString()), 201);
        String code = created.path("code").asString();
        var hidden = send("POST", PATH + "/" + code + "/cancel", null, other.token(), null);
        var missing = send("POST", PATH + "/DT-2611-ABSENT/cancel", null, other.token(), null);
        error(hidden, 404, "BOOKING_NOT_FOUND");
        error(missing, 404, "BOOKING_NOT_FOUND");
        assertEquals(mapper.readTree(missing.body()), mapper.readTree(hidden.body()));
        var state = cancellationState(code);
        assertEquals("PENDING_PAYMENT", state.get("booking_status"));
        assertEquals("HELD", state.get("reservation_status"));
        assertEquals(1L, state.get("history_count"));
        assertEquals(created, bookingSuccess(send("GET", PATH + "/" + code, null, owner.token(), null), 200));
    }

    /** Thiếu JWT hoặc nhân viên thuần không được đi vào luồng khách huỷ đơn. */
    @Test
    void rejectsUnauthenticatedAndStaffCancellation() throws Exception {
        var owner = customer(true, "B", "2025-01-01");
        String code = bookingSuccess(create(owner, quote(owner, vehicle(5), "DAILY"), UUID.randomUUID().toString()), 201)
                .path("code").asString();
        error(send("POST", PATH + "/" + code + "/cancel", null, null, null), 401, "UNAUTHENTICATED");
        for (String token : List.of(tokens.adminToken(clock), tokens.branchStaffToken(clock), tokens.documentVerifierToken(clock))) {
            error(send("POST", PATH + "/" + code + "/cancel", null, token, null), 403, "ACCESS_DENIED");
        }
        assertEquals("PENDING_PAYMENT", cancellationState(code).get("booking_status"));
        assertEquals("HELD", cancellationState(code).get("reservation_status"));
    }

    /** Hai HTTP thật gọi huỷ cùng lúc: một 200, một 422, lịch sử/nhả chỗ chỉ xảy ra một lần. */
    @Test
    void concurrentHttpCancellationsHaveOneWinner() throws Exception {
        var owner = customer(true, "B", "2025-01-01");
        String code = bookingSuccess(create(owner, quote(owner, vehicle(5), "DAILY"), UUID.randomUUID().toString()), 201)
                .path("code").asString();
        var barrier = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            Callable<HttpResponse<String>> action = () -> {
                barrier.await(10, TimeUnit.SECONDS);
                return send("POST", PATH + "/" + code + "/cancel", null, owner.token(), null);
            };
            var first = pool.submit(action);
            var second = pool.submit(action);
            var results = List.of(first.get(20, TimeUnit.SECONDS), second.get(20, TimeUnit.SECONDS));
            assertEquals(List.of(200, 422), results.stream().map(HttpResponse::statusCode).sorted().toList());
            for (var response : results) {
                if (response.statusCode() == 200) assertEquals("CANCELLED", bookingSuccess(response, 200).path("status").asString());
                else error(response, 422, "BOOKING_INVALID_STATUS_TRANSITION");
            }
        }
        var state = cancellationState(code);
        assertEquals("CANCELLED", state.get("booking_status"));
        assertEquals("RELEASED", state.get("reservation_status"));
        assertEquals(2L, state.get("history_count"));
    }

    /** Đọc độc lập sau HTTP, không coi response 200 là đủ để chứng minh nhả chỗ. */
    private Map<String, Object> cancellationState(String code) {
        return jdbc.queryForMap(sql.load("sql/booking/read_cancellation_state_for_use_case_test.sql"), Map.of("code", code));
    }

    @Test
    void accountantRecordsPartialThenExcessAndReplayPreservesFirstResult() throws Exception {
        var owner = customer(true, "B", "2025-01-01");
        var quote = quote(owner, vehicle(5), "DAILY");
        String bookingKey = UUID.randomUUID().toString();
        var created = bookingSuccess(create(owner, quote, bookingKey), 201);
        String code = created.path("code").asString();
        long deposit = created.path("deposit").longValue();
        String accountant = tokens.accountantToken(clock);
        String key = UUID.randomUUID().toString();
        var partial = Map.of("amount", 30, "bankTransactionReference", UUID.randomUUID().toString());
        var first = success(send("POST", receiptPath(code), partial, accountant, key), 201);
        assertEquals(Set.of("code", "bookingCode", "amount", "recordedAt"), Set.copyOf(first.propertyNames()));
        assertEquals(code, first.path("bookingCode").asString());
        assertEquals(30, first.path("amount").longValue());
        assertTrue(first.path("code").asString().matches("TT-[0-9]{4}-[A-Z0-9]{8}"));
        assertReceiptState(code, "PENDING_PAYMENT", "HELD", 1, 0, 0);

        var excess = Map.of("amount", deposit, "bankTransactionReference", UUID.randomUUID().toString());
        success(send("POST", receiptPath(code), excess, accountant, UUID.randomUUID().toString()), 201);
        assertReceiptState(code, "CONFIRMED", "CONFIRMED", 2, 1, 30);
        var view = bookingSuccess(send("GET", PATH + "/" + code, null, owner.token(), null), 200);
        assertEquals("CONFIRMED", view.path("status").asString());
        assertEquals("PAID", view.path("depositStatus").asString());
        assertEquals(created, bookingSuccess(create(owner, quote, bookingKey), 201));
        assertEquals(first, success(send("POST", receiptPath(code), partial, accountant, key), 201));
        error(send("POST", receiptPath(code), excess, accountant, key), 409, "IDEMPOTENCY_KEY_REUSED");
        error(send("POST", receiptPath(code), excess, tokens.adminToken(clock), UUID.randomUUID().toString()),
                409, "PAYMENT_TRANSACTION_ALREADY_RECORDED");
        assertReceiptState(code, "CONFIRMED", "CONFIRMED", 2, 1, 30);
    }

    @Test
    void cancelAfterPartialAndReceiveLateWithoutResurrectingBooking() throws Exception {
        var owner = customer(true, "B", "2025-01-01");
        var created = bookingSuccess(create(owner, quote(owner, vehicle(5), "DAILY"), UUID.randomUUID().toString()), 201);
        String code = created.path("code").asString();
        String accountant = tokens.accountantToken(clock);
        success(send("POST", receiptPath(code), receiptBody(25), accountant, UUID.randomUUID().toString()), 201);
        bookingSuccess(send("POST", PATH + "/" + code + "/cancel", null, owner.token(), null), 200);
        assertReceiptState(code, "CANCELLED", "RELEASED", 1, 0, 25);
        var body = receiptBody(created.path("deposit").longValue());
        var key = UUID.randomUUID().toString();
        var first = success(send("POST", receiptPath(code), body, accountant, key), 201);
        assertEquals(first, success(send("POST", receiptPath(code), body, accountant, key), 201));
        assertReceiptState(code, "CANCELLED", "RELEASED", 2, 0, 25 + created.path("deposit").longValue());
    }

    @Test
    void onlyAuthorizedPaymentActorsMayRecordAndManagerNeedsOwnBranchAndReason() throws Exception {
        var owner = customer(true, "B", "2025-01-01");
        var created = bookingSuccess(create(owner, quote(owner, vehicle(5), "DAILY"), UUID.randomUUID().toString()), 201);
        String code = created.path("code").asString();
        String path = receiptPath(code);
        var body = receiptBody(created.path("deposit").longValue());
        var key = UUID.randomUUID().toString();
        String accountant = tokens.accountantToken(clock);
        error(send("POST", path, body, null, key), 401, "UNAUTHENTICATED");
        error(send("POST", path, body, owner.token(), key), 403, "ACCESS_DENIED");
        error(send("POST", path, body, tokens.branchStaffToken(clock), key), 403, "ACCESS_DENIED");
        error(send("POST", path, body, accountant, null), 400, "INVALID_REQUEST");
        error(send("POST", path, receiptBody(0), accountant, key), 400, "INVALID_REQUEST");
        String manager = tokens.branchManagerToken(clock);
        String managerCode = success(send("GET", "/api/v1/admin/accounts/me", null, manager, null), 200)
                .path("code").asString();
        error(send("POST", path, body, manager, key), 403, "ACCESS_DENIED");
        var branch = created.path("branchCode").asString();
        jdbc.update("""
                INSERT INTO identity.staff_branch_assignment(account_id, branch_id, staff_role, assigned_at)
                SELECT a.id, b.id, 'BRANCH_MANAGER', now()
                FROM identity.account a CROSS JOIN branch.branch b
                WHERE a.code = :manager AND b.code = :branch
                """, Map.of("manager", managerCode, "branch", branch));
        error(send("POST", path, body, manager, key), 422, "PAYMENT_OVERRIDE_REASON_REQUIRED");
        var other = customer(true, "B", "2025-01-01");
        var otherBooking = bookingSuccess(create(other, quote(other, vehicle(5), "DAILY"), UUID.randomUUID().toString()), 201);
        body.put("overrideReason", "Local bank reconciliation");
        error(send("POST", receiptPath(otherBooking.path("code").asString()), body, manager, key), 403, "ACCESS_DENIED");
        assertReceiptState(code, "PENDING_PAYMENT", "HELD", 0, 0, 0);
        success(send("POST", path, body, manager, key), 201);
        assertReceiptState(code, "CONFIRMED", "CONFIRMED", 1, 1, 0);
        assertEquals("ACCOUNTANT", jdbc.queryForObject("""
                SELECT acting_for_role FROM audit.audit_event WHERE booking_code = :code
                """, Map.of("code", code), String.class));
    }

    /** Cùng mốc tạo vẫn đọc đủ hai trạng thái cọc, và loại đơn đúng khi tới biên hết hạn. */
    @Test
    void pendingDepositQueueShowsBothDeclarationStatesAndPagesSameTimestampWithoutDuplicates() throws Exception {
        var pending = customer(true, "B", "2025-01-01");
        var declaring = customer(true, "B", "2025-01-01");
        var booked = customer(true, "B", "2025-01-01");
        var cancelling = customer(true, "B", "2025-01-01");
        var first = bookingSuccess(create(pending, quote(pending, vehicle(5), "DAILY"), UUID.randomUUID().toString()), 201);
        var second = bookingSuccess(create(declaring, quote(declaring, vehicle(5), "DAILY"), UUID.randomUUID().toString()), 201);
        var confirmed = bookingSuccess(create(booked, quote(booked, vehicle(5), "DAILY"), UUID.randomUUID().toString()), 201);
        var cancelled = bookingSuccess(create(cancelling, quote(cancelling, vehicle(5), "DAILY"), UUID.randomUUID().toString()), 201);
        assertEquals(first.path("createdAt"), second.path("createdAt"));
        registerBank(declaring);
        var firstCode = first.path("code").asString();
        var secondCode = second.path("code").asString();
        var declaration = bookingSuccess(send("POST", PATH + "/" + secondCode + "/deposit-declarations", null,
                declaring.token(), null), 200);
        var accountant = tokens.accountantToken(clock);
        var confirmedCode = confirmed.path("code").asString();
        var cancelledCode = cancelled.path("code").asString();
        success(send("POST", receiptPath(confirmedCode), receiptBody(confirmed.path("deposit").longValue()),
                accountant, UUID.randomUUID().toString()), 201);
        bookingSuccess(send("POST", PATH + "/" + cancelledCode + "/cancel", null, cancelling.token(), null), 200);

        var items = pendingDeposits(accountant, 1);
        assertFalse(items.containsKey(confirmedCode));
        assertFalse(items.containsKey(cancelledCode));
        assertTrue(items.containsKey(firstCode));
        assertTrue(items.containsKey(secondCode));
        assertEquals(Set.of("code", "branchCode", "deposit", "depositStatus", "depositDeclaredAt", "holdExpiresAt", "createdAt"),
                Set.copyOf(items.get(firstCode).propertyNames()));
        assertEquals("PENDING", items.get(firstCode).path("depositStatus").asString());
        assertTrue(items.get(firstCode).path("depositDeclaredAt").isNull());
        var declared = items.get(secondCode);
        assertEquals("DECLARED", declared.path("depositStatus").asString());
        for (String field : List.of("depositDeclaredAt", "holdExpiresAt", "deposit", "branchCode")) {
            assertEquals(declaration.path(field), declared.path(field));
        }
        var expected = List.of(firstCode, secondCode).stream().sorted().toList();
        assertEquals(expected, items.keySet().stream().filter(expected::contains).toList());

        when(clock.instant()).thenReturn(Instant.parse(first.path("holdExpiresAt").asString()));
        var atCutoff = pendingDeposits(tokens.adminToken(clock), 100);
        assertFalse(atCutoff.containsKey(firstCode));
        assertTrue(atCutoff.containsKey(secondCode));
        assertEquals("PENDING_PAYMENT", reads.loadOwned(firstCode, pending.code()).orElseThrow().status().name());
    }

    /** Vai cục bộ không xem hàng chờ xuyên chi nhánh, còn cursor sai phạm vi bị từ chối. */
    @Test
    void financeQueuesRejectOtherRolesAndRejectCursorFromAnotherQueueOrAccount() throws Exception {
        var customer = customer(true, "B", "2025-01-01");
        create(customer, quote(customer, vehicle(5), "DAILY"), UUID.randomUUID().toString());
        var second = customer(true, "B", "2025-01-01");
        create(second, quote(second, vehicle(5), "DAILY"), UUID.randomUUID().toString());
        var accountant = tokens.accountantToken(clock);
        var firstPage = pageEnvelope(send("GET", DEPOSIT_QUEUE + "?limit=1", null, accountant, null));
        assertTrue(firstPage.path("hasMore").booleanValue());
        String cursor = firstPage.path("nextCursor").asString();
        error(send("GET", DEPOSIT_QUEUE + "?cursor=" + cursor, null, tokens.adminToken(clock), null), 400, "INVALID_REQUEST");
        error(send("GET", REFUND_QUEUE + "?cursor=" + cursor, null, accountant, null), 400, "INVALID_REQUEST");
        for (String path : List.of(DEPOSIT_QUEUE, REFUND_QUEUE)) {
            error(send("GET", path, null, null, null), 401, "UNAUTHENTICATED");
            for (String token : List.of(customer.token(), tokens.branchStaffToken(clock), tokens.branchManagerToken(clock),
                    tokens.documentVerifierToken(clock))) {
                error(send("GET", path, null, token, null), 403, "ACCESS_DENIED");
            }
            for (String suffix : List.of("?limit=101", "?limit=0", "?limit=", "?limit=1&limit=2", "?cursor=invalid",
                    "?branchCode=CN-FAKE01")) {
                error(send("GET", path + suffix, null, accountant, null), 400, "INVALID_REQUEST");
            }
            assertTrue(pageEnvelope(send("GET", path, null, tokens.adminToken(clock), null)).path("items").size() <= 20);
        }
    }

    private Map<String, JsonNode> pendingDeposits(String token, int limit) throws Exception {
        var items = new LinkedHashMap<String, JsonNode>();
        String cursor = null;
        for (int pageNumber = 0; pageNumber < 200; pageNumber++) {
            var page = pageEnvelope(send("GET", DEPOSIT_QUEUE + "?limit=" + limit + (cursor == null ? "" : "&cursor=" + cursor),
                    null, token, null));
            assertTrue(page.path("items").size() <= limit);
            for (var item : page.path("items")) {
                assertNull(items.putIfAbsent(item.path("code").asString(), item), "Duplicate deposit across pages.");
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
        return fail("Pending deposit cursor did not reach the last page.");
    }

    private static String receiptPath(String code) {
        return "/api/v1/admin/bookings/" + code + "/receipts";
    }

    private static Map<String, Object> receiptBody(long amount) {
        return new LinkedHashMap<>(Map.of("amount", amount, "bankTransactionReference", UUID.randomUUID().toString()));
    }

    private void assertReceiptState(String code, String bookingStatus, String reservationStatus, long receipts,
            long confirmations, long amountDue) {
        var state = jdbc.queryForMap(sql.load("sql/booking/read_receipt_state_for_test.sql"), Map.of("code", code));
        assertEquals(bookingStatus, state.get("booking_status"));
        assertEquals(reservationStatus, state.get("reservation_status"));
        assertEquals(receipts, state.get("receipts"));
        assertEquals(receipts, state.get("audits"));
        assertEquals(confirmations, state.get("confirmations"));
        assertEquals(BigDecimal.valueOf(amountDue), state.get("amount_due"));
    }

    /** Khoá danh sách trường công khai; mọi item phải là tóm tắt không chứa ID số. */
    private JsonNode pageSuccess(HttpResponse<String> response) {
        var page = pageEnvelope(response);
        for (var item : page.path("items")) {
            assertEquals(Set.of("code", "vehicleCode", "branchCode", "vehicle", "branch", "startAt", "endAt", "status", "totalAmount",
                    "deposit", "balance", "holdExpiresAt", "createdAt"), Set.copyOf(item.propertyNames()));
            assertTrue(item.path("code").asString().matches("DT-[0-9]{4}-[A-Z0-9]{6}"));
            assertTrue(item.path("vehicleCode").asString().matches("XE-[A-Z0-9]{6}"));
            assertTrue(item.path("branchCode").asString().matches("CN-[A-Z0-9]{6}"));
        }
        return page;
    }

    private JsonNode pageEnvelope(HttpResponse<String> response) {
        var page = success(response, 200);
        assertEquals(Set.of("items", "nextCursor", "hasMore"), Set.copyOf(page.propertyNames()));
        assertTrue(page.path("items").isArray());
        assertTrue(page.path("hasMore").isBoolean());
        if (page.path("hasMore").booleanValue()) {
            assertFalse(page.path("items").isEmpty());
            assertTrue(page.path("nextCursor").isString());
            assertFalse(page.path("nextCursor").asString().isBlank());
        } else assertTrue(page.path("nextCursor").isNull());
        return page;
    }

    /** Lấy mã đúng thứ tự HTTP mà không dựa vào ID của hàng SQL. */
    private List<String> pageCodes(JsonNode page) {
        var codes = new ArrayList<String>();
        for (var item : page.path("items")) codes.add(item.path("code").asString());
        return codes;
    }

    /** BR-214/238: thiếu ngân hàng không gia hạn; lưu ngân hàng rồi báo đúng một lần, replay vẫn nguyên bản. */
    @Test void declaresDepositThroughHttpAndReplaysOriginalCreation() throws Exception {
        var owner = customer(true, "B", "2025-01-01");
        var quote = quote(owner, vehicle(5), "DAILY"); String key = UUID.randomUUID().toString();
        var created = bookingSuccess(create(owner, quote, key), 201);
        String code = created.path("code").asString(); String path = PATH + "/" + code + "/deposit-declarations";
        error(send("POST", path, null, owner.token(), null), 422, "BANK_ACCOUNT_REQUIRED");
        assertEquals(created, bookingSuccess(send("GET", PATH + "/" + code, null, owner.token(), null), 200));
        registerBank(owner);
        var at = NOW.plusSeconds(60); when(clock.instant()).thenReturn(at);
        var declared = bookingSuccess(send("POST", path, Map.of("amount", 1, "holdExpiresAt", "2099-01-01T00:00:00Z",
                "declaredAt", "2099-01-01T00:00:00Z"), owner.token(), null), 200);
        assertEquals("DECLARED", declared.path("depositStatus").asString());
        assertEquals("PENDING_PAYMENT", declared.path("status").asString());
        assertEquals(at, Instant.parse(declared.path("depositDeclaredAt").asString()));
        assertEquals(at.plus(Duration.ofHours(12)), Instant.parse(declared.path("holdExpiresAt").asString()));
        assertEquals(created.path("deposit"), declared.path("deposit"));
        assertEquals(created.path("depositTransfer"), declared.path("depositTransfer"));
        assertEquals(created, bookingSuccess(create(owner, quote, key), 201));
        assertEquals(declared, bookingSuccess(send("GET", PATH + "/" + code, null, owner.token(), null), 200));
        error(send("POST", path, null, owner.token(), null), 409, "DEPOSIT_ALREADY_DECLARED");
        var cancelled = bookingSuccess(send("POST", PATH + "/" + code + "/cancel", null, owner.token(), null), 200);
        assertEquals(declared.path("holdExpiresAt"), cancelled.path("holdExpiresAt"));
        assertEquals(declared.path("depositDeclaredAt"), cancelled.path("depositDeclaredAt"));
        assertEquals("RELEASED", cancellationState(code).get("reservation_status"));
    }

    /** Sai chủ/không tồn tại cùng 404; thiếu token 401; vai nhân viên thuần 403. */
    @Test void declarationChecksAuthenticationRoleAndOwnership() throws Exception {
        var owner = customer(true, "B", "2025-01-01"); var other = customer(false, "B", "2025-01-01");
        var created = bookingSuccess(create(owner, quote(owner, vehicle(5), "DAILY"), UUID.randomUUID().toString()), 201);
        String path = PATH + "/" + created.path("code").asString() + "/deposit-declarations";
        error(send("POST", path, null, other.token(), null), 404, "BOOKING_NOT_FOUND");
        error(send("POST", PATH + "/DT-2611-ABSENT/deposit-declarations", null, other.token(), null), 404, "BOOKING_NOT_FOUND");
        error(send("POST", path, null, null, null), 401, "UNAUTHENTICATED");
        for (String token : List.of(tokens.adminToken(clock), tokens.branchStaffToken(clock), tokens.documentVerifierToken(clock)))
            error(send("POST", path, null, token, null), 403, "ACCESS_DENIED");
    }

    /** Hai request HTTP thật: chỉ một 200, lần kia 409; không ghi nhận tiền từ lời khai của khách. */
    @Test void concurrentHttpDepositDeclarationsHaveOneWinner() throws Exception {
        var owner = customer(true, "B", "2025-01-01"); registerBank(owner);
        var created = bookingSuccess(create(owner, quote(owner, vehicle(5), "DAILY"), UUID.randomUUID().toString()), 201);
        String code = created.path("code").asString(); var barrier = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            Callable<HttpResponse<String>> action = () -> {
                barrier.await(10, TimeUnit.SECONDS);
                return send("POST", PATH + "/" + code + "/deposit-declarations", null, owner.token(), null);
            };
            var first = pool.submit(action); var second = pool.submit(action);
            var results = List.of(first.get(20, TimeUnit.SECONDS), second.get(20, TimeUnit.SECONDS));
            assertEquals(List.of(200, 409), results.stream().map(HttpResponse::statusCode).sorted().toList());
            error(results.stream().filter(r -> r.statusCode() == 409).findFirst().orElseThrow(), 409, "DEPOSIT_ALREADY_DECLARED");
        }
        var state = jdbc.queryForMap(sql.load("sql/booking/read_declaration_state_for_test.sql"), Map.of("code", code));
        assertEquals(state.get("booking_expiry"), state.get("reservation_expiry"));
        assertEquals(state.get("deposit_declared_at"), state.get("hold_extended_at"));
        assertEquals(0L, state.get("receipts"));
    }

    /** Thời lượng lấy từ bản sao 17 giờ đã tạo, không phải hằng 12 giờ hay cấu hình hiện tại. */
    @Test void declarationUsesFrozenDurationAfterGatewayChanges() throws Exception {
        var owner = customer(true, "B", "2025-01-01"); registerBank(owner);
        org.mockito.Mockito.doReturn(new com.carrental.payment.domain.DepositPaymentTerms(
                "LOCAL-TEST-BANK", "0000123456", "LOCAL TEST COMPANY", Duration.ofHours(17)))
                .when(paymentGateway).depositTerms();
        var created = bookingSuccess(create(owner, quote(owner, vehicle(5), "DAILY"), UUID.randomUUID().toString()), 201);
        org.mockito.Mockito.doCallRealMethod().when(paymentGateway).depositTerms();
        String code = created.path("code").asString();
        var declared = bookingSuccess(send("POST", PATH + "/" + code + "/deposit-declarations", null, owner.token(), null), 200);
        assertEquals(NOW.plus(Duration.ofHours(17)), Instant.parse(declared.path("holdExpiresAt").asString()));
    }

    /** Dùng API thật lưu tài khoản giả, không can thiệp trực tiếp bảng identity. */
    private void registerBank(Customer owner) throws Exception {
        success(send("PUT", "/api/v1/client/accounts/me/bank-account",
                Map.of("bankCode", "LOCAL TEST", "accountNumber", "0000123456", "accountHolder", "LOCAL TEST CUSTOMER"), owner.token(), null), 200);
    }

    /** Tạo tài khoản bằng HTTP rồi gắn metadata giả, không giả CallerDirectory hay bỏ consent. */
    private Customer customer(boolean verified, String licenseClass, String issuedOn) throws Exception {
        String token = tokens.newCustomerToken(clock);
        String code = success(send("GET", "/api/v1/client/accounts/me", null, token, null), 200).path("code").asString();
        if (verified) documents.verified(code, licenseClass, issuedOn);
        return new Customer(token, code);
    }

    /** Xe thật qua vòng đời DRAFT → PENDING_APPROVAL → ACTIVE, giá và giấy tờ hợp lệ. */
    private String vehicle(int seats) throws Exception {
        String admin = tokens.adminToken(clock);
        String branch = success(send("POST", "/api/v1/admin/branches", Map.of("latitude", 10.76, "longitude", 106.66,
                "name", "Booking HTTP fixture", "address", "Local test address"), admin, null), 201).path("code").asString();
        String code = success(send("POST", "/api/v1/admin/vehicles", Map.of("plateNumber", "T09-" + UUID.randomUUID(),
                "branchCode", branch, "fuelType", "PETROL", "seats", seats, "transmission", "AUTOMATIC",
                "make", "Toyota", "model", "Booking HTTP fixture", "dailyRate", 1_000_000,
                "inspectionExpiresOn", "2030-01-01", "liabilityInsuranceExpiresOn", "2030-01-01"), admin, null), 201)
                .path("code").asString();
        success(send("POST", "/api/v1/admin/vehicles/" + code + "/submit-for-approval", null, admin, null), 200);
        success(send("POST", "/api/v1/admin/vehicles/" + code + "/approve", null, admin, null), 200);
        return code;
    }

    /** Khoảng thuê 10:00–18:00 giờ VN, trước lịch lễ fixture và trong cửa sổ sáu tháng. */
    private JsonNode quote(Customer owner, String vehicle, String rentalType) throws Exception {
        return success(send("POST", "/api/v1/client/quotes", Map.of("vehicleCode", vehicle, "rentalType", rentalType,
                "driveMode", "SELF_DRIVE", "pickupMethod", "BRANCH", "startAt", "2026-11-13T03:00:00Z",
                "endAt", "2026-11-13T11:00:00Z"), owner.token(), null), 201);
    }

    /** Gửi đúng hợp đồng tạo đơn, không tự tính giá hoặc hạn trong client. */
    private HttpResponse<String> create(Customer owner, JsonNode quote, String key) throws Exception {
        return send("POST", PATH, Map.of("quoteCode", quote.path("code").asString()), owner.token(), key);
    }

    /** Gửi JWT và header qua HTTP thật; không in token trong thông báo assertion. */
    private HttpResponse<String> send(String method, String path, Object body, String token, String key) throws Exception {
        var builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path)).timeout(Duration.ofSeconds(15))
                .header("Accept", "application/json").header("Content-Type", "application/json")
                .header("X-Client-Platform", "web").header("X-Client-Version", "0.0.1");
        if (token != null) builder.header("Authorization", "Bearer " + token);
        if (key != null) builder.header("Idempotency-Key", key);
        builder.method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)));
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    /** Mọi response của tài khoản/đơn không được cache và có requestId để tra log. */
    private JsonNode envelope(HttpResponse<String> response, int status) {
        assertEquals(status, response.statusCode(), response.body());
        assertTrue(response.headers().firstValue("X-Request-Id").orElseThrow().matches("[A-Za-z0-9-]{1,64}"));
        assertTrue(response.headers().firstValue("Cache-Control").orElseThrow().contains("no-store"));
        var root = mapper.readTree(response.body());
        assertEquals(Set.of("success", "data", "error"), Set.copyOf(root.propertyNames()));
        return root;
    }

    /** Kiểm envelope thành công trước khi dùng mã làm fixture cho request sau. */
    private JsonNode success(HttpResponse<String> response, int status) {
        var root = envelope(response, status);
        assertTrue(root.path("success").booleanValue()); assertTrue(root.path("error").isNull());
        return root.path("data");
    }

    /** Hợp đồng response khóa danh sách trường để ID số/cấu hình không lọt ra ngoài. */
    private JsonNode bookingSuccess(HttpResponse<String> response, int status) {
        var data = success(response, status);
        assertEquals(Set.of("code", "quoteCode", "vehicleCode", "branchCode", "vehicle", "branch", "startAt", "endAt", "rentalType",
                "driveMode", "pickupMethod", "lines", "rentalAmount", "insuranceFee", "totalAmount", "depositRatio",
                "deposit", "balance", "status", "holdExpiresAt", "createdAt", "statusChangedAt", "depositTransfer", "depositStatus", "depositDeclaredAt"), Set.copyOf(data.propertyNames()));
        assertTrue(data.path("code").asString().matches("DT-[0-9]{4}-[A-Z0-9]{6}"));
        for (var line : data.path("lines")) assertEquals(Set.of("type", "dayType", "startAt", "hours", "dailyRate", "uplift", "amount"),
                Set.copyOf(line.propertyNames()));
        return data;
    }

    /** Lỗi phá hoại phải đúng HTTP/mã lỗi và không lộ chi tiết triển khai. */
    private void error(HttpResponse<String> response, int status, String code) {
        var root = envelope(response, status);
        assertFalse(root.path("success").booleanValue()); assertTrue(root.path("data").isNull());
        assertEquals(code, root.path("error").path("code").asString());
        assertFalse(response.body().contains("com.carrental")); assertFalse(response.body().contains("INSERT INTO"));
    }

    /** Đọc độc lập các schema sau response để phát hiện hold mồ côi hoặc claim commit khi request lỗi. */
    private void assertCounts(Customer owner, String vehicle, long bookings, long holds) {
        long vehicleId = vehicles.findByCode(vehicle).orElseThrow().id();
        var counts = jdbc.queryForMap(sql.load("sql/booking/read_creation_counts_for_use_case_test.sql"),
                Map.of("owner", owner.code(), "vehicleId", vehicleId));
        for (String field : List.of("headers", "history", "keys")) assertEquals(bookings, counts.get(field), field);
        assertEquals(holds, counts.get("reservations")); assertEquals(holds, counts.get("held"));
    }

    /** Danh tính fixture chỉ giữ trong test, không xuất token qua toString. */
    private record Customer(String token, String code) {
        /** Không lộ token nếu framework in fixture khi assertion lỗi. */
        @Override public String toString() { return "Customer[code=" + code + "]"; }
    }

    /** Đóng client/selector khi context test kết thúc. */
    @TestConfiguration(proxyBeanMethods = false)
    static class ApiConfiguration {
        /** Dùng chung client an toàn cho hai request đồng thời. */
        @Bean(destroyMethod = "close") HttpClient bookingApiHttpClient() { return HttpClient.newHttpClient(); }
    }
}
