package com.carrental.shared.config;

import com.carrental.PostgresTestConfiguration;
import com.carrental.shared.error.ErrorCode;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Kiểm hợp đồng từ MVC và Security thật, sử dụng CSDL riêng của integration test. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
@Import(PostgresTestConfiguration.class)
class OpenApiContractIntegrationTest {
    private static final Path SNAPSHOT = Path.of("openapi", "openapi.json");
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired private WebApplicationContext context;
    @Autowired @Qualifier("springSecurityFilterChain") private Filter security;

    /** So sánh JSON theo cấu trúc và báo đúng đường dẫn khác đầu tiên. */
    @Test
    void generatedContractMatchesCheckedInSnapshot() throws Exception {
        JsonNode actual = readOpenApi();
        if (Boolean.getBoolean("openapi.update")) {
            Files.createDirectories(SNAPSHOT.getParent());
            Files.writeString(SNAPSHOT, JSON.writerWithDefaultPrettyPrinter().writeValueAsString(actual) + "\n");
        }
        assertThat(SNAPSHOT).as("Chạy mvn -Dtest=OpenApiContractIntegrationTest -Dopenapi.update=true test để sinh đặc tả")
                .isRegularFile();
        JsonNode expected = JSON.readTree(Files.readString(SNAPSHOT));
        assertThat(firstDifference(expected, actual, "")).as(
                "Mở %s, xem JSON Pointer bị lệch và cập nhật đặc tả từ code", SNAPSHOT).isNull();
    }

    /** Kiểm kiểu cụ thể của hai envelope, cả DTO lồng trong trang, và mã lỗi thực tế. */
    @Test
    void describesAccountCursorPageAndErrorCodes() throws Exception {
        JsonNode spec = readOpenApi();
        assertThat(spec.path("openapi").asString()).startsWith("3.1.");
        assertThat(spec.at("/servers/0/url").asString()).isEqualTo("/");
        JsonNode account = payload(spec, "/api/v1/client/accounts/me", "get", "200");
        assertThat(account.at("/properties/roles/items/type").asString()).isEqualTo("string");
        assertThat(account.path("required").valueStream().map(JsonNode::asString))
                .contains("code", "phoneNumber", "roles", "branchCode", "termsVersion", "consentedAt");
        assertThat(account.at("/properties/branchCode/type").valueStream().map(JsonNode::asString))
                .containsExactlyInAnyOrder("string", "null");

        JsonNode page = payload(spec, "/api/v1/admin/bookings/pending-deposits", "get", "200");
        assertThat(page.path("required").valueStream().map(JsonNode::asString))
                .containsExactlyInAnyOrder("items", "nextCursor", "hasMore");
        assertThat(resolve(spec, page.at("/properties/items/items")).at("/properties/code/type").asString())
                .isEqualTo("string");
        assertThat(spec.at("/components/schemas/ErrorCode/enum").valueStream().map(JsonNode::asString))
                .containsExactlyInAnyOrderElementsOf(Arrays.stream(ErrorCode.values()).map(ErrorCode::name).toList());
        assertThat(spec.at("/components/schemas/ApiFailure/properties/error/properties/code/$ref").asString())
                .isEqualTo("#/components/schemas/ErrorCode");
        JsonNode successEnvelope = spec.at("/components/schemas/ApiResponseCurrentAccountResponse/properties");
        assertThat(successEnvelope.at("/data/$ref").asString()).isEqualTo("#/components/schemas/CurrentAccountResponse");
        assertThat(successEnvelope.at("/data/type").isMissingNode()).isTrue();
        assertThat(successEnvelope.at("/error/type").asString()).isEqualTo("null");
        var documentHead = spec.at("/components/schemas/DocumentHeadResponse/properties/activeVerifiedSubmission");
        assertThat(documentHead.at("/anyOf/0/$ref").asString()).isEqualTo("#/components/schemas/DocumentStatusResponse");
        assertThat(documentHead.at("/anyOf/1/type").asString()).isEqualTo("null");
    }

    /** Kiểm các tham số query mà MVC nhận qua map và schema thành công do ResponseEntity trả. */
    @Test
    void describesSearchParametersAndCreatedBooking() throws Exception {
        JsonNode spec = readOpenApi();
        JsonNode search = spec.at("/paths/~1api~1v1~1public~1vehicles/get");
        assertThat(search.path("security").isMissingNode()).isTrue();
        assertThat(search.path("parameters").valueStream()
                .filter(parameter -> parameter.path("required").asBoolean(false))
                .map(parameter -> parameter.path("name").asString()))
                .containsExactlyInAnyOrder("latitude", "longitude", "startInclusive", "endExclusive", "rentalType", "driveMode");
        JsonNode booking = payload(spec, "/api/v1/client/bookings", "post", "201");
        assertThat(booking.at("/properties/code/type").asString()).isEqualTo("string");
        JsonNode create = spec.at("/paths/~1api~1v1~1client~1bookings/post");
        assertThat(create.at("/responses/201/headers/Location").isObject()).isTrue();
        assertThat(create.path("parameters").valueStream()
                .filter(parameter -> parameter.path("required").asBoolean(false))
                .map(parameter -> parameter.path("name").asString())).contains("Idempotency-Key");
    }

    /** BR-808: bắt buộc có hai trường, kể cả khi giá trị hiện tại là null. */
    @Test
    void describesNullableDisplayAndSearchCoordinates() throws Exception {
        var schemas = readOpenApi().at("/components/schemas");
        for (String name : java.util.List.of("QuoteResponse", "BookingResponse", "BookingListItemResponse")) {
            var display = schemas.path(name);
            assertThat(display.path("required").valueStream().map(JsonNode::asString)).contains("vehicle", "branch");
            assertThat(display.at("/properties/vehicle/anyOf/0/$ref").asString())
                    .isEqualTo("#/components/schemas/VehicleDisplayResponse");
            assertThat(display.at("/properties/vehicle/anyOf/1/type").asString()).isEqualTo("null");
            assertThat(display.at("/properties/branch/anyOf/0/$ref").asString())
                    .isEqualTo("#/components/schemas/BranchDisplayResponse");
            assertThat(display.at("/properties/branch/anyOf/1/type").asString()).isEqualTo("null");
        }
        assertThat(schemas.at("/VehicleDisplayResponse/properties").propertyNames())
                .containsExactlyInAnyOrder("code", "make", "model");
        assertThat(schemas.at("/BranchDisplayResponse/properties").propertyNames())
                .containsExactlyInAnyOrder("code", "name", "address");
        var search = schemas.path("SearchBranchResponse");
        assertThat(search.path("required").valueStream().map(JsonNode::asString)).contains("latitude", "longitude");
        assertThat(search.at("/properties/latitude/type").asString()).isEqualTo("number");
        assertThat(search.at("/properties/longitude/type").asString()).isEqualTo("number");
    }

    private JsonNode readOpenApi() throws Exception {
        var mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(security).build();
        return JSON.readTree(mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray());
    }

    private static JsonNode payload(JsonNode spec, String path, String method, String status) {
        JsonNode operation = spec.path("paths").path(path).path(method);
        JsonNode schema = operation.path("responses").path(status).at("/content/application~1json/schema");
        return resolve(spec, resolve(spec, schema).at("/properties/data"));
    }

    private static JsonNode resolve(JsonNode spec, JsonNode schema) {
        return schema.has("$ref") ? spec.at(schema.path("$ref").asString().substring(1)) : schema;
    }

    /** Jackson bỏ qua thứ tự key của object khi so sánh, nhưng giữ thứ tự phần tử trong array. */
    private static String firstDifference(JsonNode expected, JsonNode actual, String path) {
        if (expected.equals(actual)) {
            return null;
        }
        if (expected.isObject() && actual.isObject()) {
            var keys = new TreeSet<String>();
            keys.addAll(expected.propertyNames());
            keys.addAll(actual.propertyNames());
            for (String key : keys) {
                String child = path + "/" + key.replace("~", "~0").replace("/", "~1");
                String difference = firstDifference(expected.path(key), actual.path(key), child);
                if (difference != null) {
                    return difference;
                }
            }
        } else if (expected.isArray() && actual.isArray()) {
            for (int index = 0; index < Math.max(expected.size(), actual.size()); index++) {
                String difference = firstDifference(expected.path(index), actual.path(index), path + "/" + index);
                if (difference != null) {
                    return difference;
                }
            }
        }
        return path.isEmpty() ? "/" : path;
    }
}
