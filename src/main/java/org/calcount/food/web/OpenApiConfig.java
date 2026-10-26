package org.calcount.food.web;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.servers.Server;
import io.swagger.v3.oas.models.tags.Tag;
import java.util.List;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The OpenAPI description served at {@code /v3/api-docs} (YAML at {@code /v3/api-docs.yaml}).
 * It is generated from the controllers; the committed copy in {@code docs/openapi.yaml} is checked
 * by {@code OpenApiDocumentTest}, so the two cannot drift apart.
 */
@Configuration
class OpenApiConfig {

    static final String PROBLEM_MEDIA_TYPE = "application/problem+json";

    @Bean
    OpenAPI foodServiceApi() {
        return new OpenAPI()
                .addServersItem(new Server().url("/").description("This service, e.g. http://food-service:8080"))
                .info(new Info()
                        .title("calcount food-service API")
                        .version("v1")
                        .description("""
                                Internal REST API of the food-service, the only service that writes to Postgres.
                                Callers are the nutrition-worker and the bot-gateway, never the browser or Telegram.

                                **Users.** Every endpoint takes the internal `userId` (never a Telegram id); the gateway
                                obtains it from `PUT /identities/{provider}/{externalId}`.

                                **Idempotency.** Every POST and PATCH requires an `Idempotency-Key` header (1 to 255
                                characters, not blank). The first call runs and its response is stored; a repeat with the same key
                                and the same request returns the stored response; the same key with a different request is
                                `422`; a repeat that waits more than 2 seconds for a first call still running is `409`.
                                Keys are kept 7 days.
                                `PUT` and `DELETE` are idempotent by method and need no key.

                                **Errors** are Problem Details (RFC 9457, `application/problem+json`). The `type` is
                                `urn:calcount:problem:<code>`; the codes are listed in the `Problem` schema.
                                """))
                .tags(List.of(
                        new Tag().name("Users").description("Accounts and their preferences"),
                        new Tag().name("Foods").description("Search and lookup in own data and external sources"),
                        new Tag().name("Entries").description("The diary: log, edit, delete and undo meals"),
                        new Tag().name("Stats").description("Totals per day and per date range"),
                        new Tag().name("Usage").description("Claude token usage per user"),
                        new Tag().name("Replies").description("Which replies the gateway has already sent")));
    }

    /** The Problem schema, shared by every error response. */
    @Bean
    OpenApiCustomizer problemSchema() {
        return openApi -> openApi.getComponents().addSchemas("Problem", new ObjectSchema()
                .description("Problem Details (RFC 9457)")
                .addProperty("type", new StringSchema()
                        .description("One of urn:calcount:problem:invalid-request, invalid-idempotency-key, "
                                + "idempotency-key-reuse, request-in-progress, not-found, service-unavailable, internal")
                        .example("urn:calcount:problem:not-found"))
                .addProperty("title", new StringSchema().example("Not found"))
                .addProperty("status", new IntegerSchema().example(404))
                .addProperty("detail", new StringSchema().example("Food 42 not found"))
                .addProperty("instance", new StringSchema().description("The request path")));
    }

    /** Every operation can fail with 400 (bad input) and 500; the specific ones are annotated per method. */
    @Bean
    OperationCustomizer commonErrors() {
        return (operation, handlerMethod) -> {
            addProblem(operation, "400", "Invalid request or Idempotency-Key");
            addProblem(operation, "500", "Unexpected error");
            return operation;
        };
    }

    private static void addProblem(Operation operation, String status, String description) {
        if (operation.getResponses().containsKey(status)) {
            return;
        }
        Schema<?> problem = new Schema<>().$ref("#/components/schemas/Problem");
        operation.getResponses().addApiResponse(status, new ApiResponse().description(description)
                .content(new Content().addMediaType(PROBLEM_MEDIA_TYPE, new MediaType().schema(problem))));
    }
}
