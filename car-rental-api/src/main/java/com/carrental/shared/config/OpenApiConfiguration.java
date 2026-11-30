package com.carrental.shared.config;

import com.carrental.shared.error.ErrorCode;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.headers.Header;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.BooleanSchema;
import io.swagger.v3.oas.models.media.ComposedSchema;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.HeaderParameter;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;

/** Khai báo phần hợp đồng chung của REST theo api-guideline §2, §4 và §8a. */
@Configuration(proxyBeanMethods = false)
@Profile("local")
class OpenApiConfiguration {
    private static final String BEARER = "bearerAuth";
    private static final String SCHEMA_PATH = "#/components/schemas/";
    private static final String FAILURE_RESPONSE = "#/components/responses/ApiFailure";
    private static final String REQUEST_ID = "X-Request-Id";

    /** Cố định operationId khi nhiều controller có cùng tên phương thức. */
    @Bean
    OperationCustomizer nameOperations() {
        return (operation, handler) -> operation.operationId(
                handler.getBeanType().getSimpleName() + "_" + handler.getMethod().getName());
    }

    /** Sinh đặc tả độc lập với hostname và cổng của request dùng để lấy tài liệu. */
    @Bean
    OpenAPI carRentalOpenApi() {
        return new OpenAPI()
                .info(new Info().title("Car Rental API").version("v1"))
                .addServersItem(new Server().url("/"))
                .components(new Components().addSecuritySchemes(BEARER,
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")));
    }

    /** Gắn schema lỗi và metadata HTTP sau khi springdoc đã quét các controller. */
    @Bean
    OpenApiCustomizer documentHttpContract() {
        return openApi -> {
            addErrorComponents(openApi.getComponents());
            openApi.getComponents().getSchemas().forEach(OpenApiConfiguration::describeResponseSchema);
            openApi.getPaths().forEach((path, item) -> item.readOperations().forEach(operation -> {
                operation.addParametersItem(new HeaderParameter().name("X-Client-Platform")
                        .schema(new StringSchema()._enum(List.of("ios", "android", "web"))));
                operation.addParametersItem(new HeaderParameter().name("X-Client-Version").schema(new StringSchema()));
                operation.addParametersItem(new HeaderParameter().name(REQUEST_ID).schema(new StringSchema()));

                var responses = operation.getResponses();
                responses.values().forEach(response -> response.addHeaderObject(
                        REQUEST_ID, new Header().$ref("#/components/headers/" + REQUEST_ID)));
                responses.putIfAbsent("default", new ApiResponse().$ref(FAILURE_RESPONSE));
                if (path.startsWith("/api/v1/client/") || path.startsWith("/api/v1/admin/")) {
                    operation.addSecurityItem(new SecurityRequirement().addList(BEARER));
                    responses.putIfAbsent("401", new ApiResponse().$ref(FAILURE_RESPONSE));
                    responses.putIfAbsent("403", new ApiResponse().$ref(FAILURE_RESPONSE));
                }
            }));
        };
    }

    /** Trường ref hoặc enum có thể null phải biểu diễn hai giá trị thay thế trong OpenAPI 3.1. */
    private static void describeResponseSchema(String name, Schema<?> schema) {
        var properties = schema.getProperties();
        if (properties == null) {
            return;
        }
        if (name.startsWith("ApiResponse") && properties.keySet().containsAll(List.of("success", "data", "error"))) {
            var success = new BooleanSchema();
            success.setEnum(List.of(true));
            properties.put("success", success);
            properties.put("error", nullValue());
        }
        properties.replaceAll((property, value) -> nullableReferenceOrEnum(value));
    }

    private static Schema<?> nullableReferenceOrEnum(Schema<?> schema) {
        if (schema.getTypes() == null || !schema.getTypes().contains("null")
                || (schema.get$ref() == null && schema.getEnum() == null)) {
            return schema;
        }
        var nonNullTypes = new LinkedHashSet<>(schema.getTypes());
        nonNullTypes.remove("null");
        schema.setTypes(nonNullTypes.isEmpty() ? null : nonNullTypes);
        return new ComposedSchema().addAnyOfItem(schema).addAnyOfItem(nullValue());
    }

    private static Schema<?> nullValue() {
        var schema = new Schema<>();
        schema.addType("null");
        return schema;
    }

    private static void addErrorComponents(Components components) {
        var codes = new StringSchema();
        codes.setEnum(Arrays.stream(ErrorCode.values()).map(ErrorCode::name).sorted().toList());
        var error = new ObjectSchema()
                .addProperty("code", new Schema<>().$ref(SCHEMA_PATH + "ErrorCode"))
                .addProperty("message", new StringSchema())
                .required(List.of("code", "message"));
        var success = new BooleanSchema();
        success.setEnum(List.of(false));
        var failure = new ObjectSchema()
                .addProperty("success", success)
                .addProperty("data", nullValue())
                .addProperty("error", error)
                .required(List.of("success", "data", "error"));
        components.addSchemas("ErrorCode", codes)
                .addSchemas("ApiFailure", failure)
                .addHeaders(REQUEST_ID, new Header().description("Mã truy vết của yêu cầu").schema(new StringSchema()))
                .addResponses("ApiFailure", new ApiResponse().description("Lỗi API")
                        .addHeaderObject(REQUEST_ID, new Header().$ref("#/components/headers/" + REQUEST_ID))
                        .content(new Content().addMediaType("application/json",
                                new MediaType().schema(new Schema<>().$ref(SCHEMA_PATH + "ApiFailure")))));
    }
}
