package com.tomato.support;

import com.tomato.auth.CurrentUser;
import com.tomato.common.ApiException;
import com.tomato.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Answers questions with an AI model, which looks up the facts by calling {@link SupportTools}.
 * Uses the OpenAI chat completions format, which Gemini, Groq, OpenRouter and others also accept.
 */
@Component
public class AiSupport {

    private static final Logger log = LoggerFactory.getLogger(AiSupport.class);

    private static final int MAX_ROUNDS = 4;
    private static final int MAX_TOKENS = 4000;
    private static final Duration TIMEOUT = Duration.ofSeconds(20);

    private static final String INSTRUCTIONS = """
            You are the support assistant for Tomato, a food delivery service.
            Before answering, look up the order with the tools, even if the customer tells you its status.
            State only facts that the tools returned. Never guess a status, time, reason or refund.
            If the tools do not answer the question, say what you do know and that you cannot see the rest.
            Refund rules: a paid order that is cancelled is refunded in full within %s.
            Customers can cancel on the order page until the restaurant accepts. You cannot cancel or refund anything
            yourself, and must not promise a refund for an order that is not cancelled.
            If the order is late, use get_delay_reason to explain why.
            Reply in plain text, in two or three short, friendly sentences.
            """.formatted(Cancellation.REFUND_TIME);

    private static final List<Map<String, Object>> TOOLS = List.of(
            tool(SupportTools.ORDER_STATUS, "Get an order's current status, whether a rider is assigned, "
                    + "the estimated minutes until delivery, whether it is paid, and if it was cancelled, by whom "
                    + "and what happens to the money."),
            tool(SupportTools.DELAY_REASON, "Find out whether an order is late, by how many minutes, and why."));

    private final SupportTools tools;
    private final JsonMapper jsonMapper;
    private final AppProperties.Support settings;
    private final RestClient api;

    public AiSupport(SupportTools tools, JsonMapper jsonMapper, AppProperties properties) {
        this.tools = tools;
        this.jsonMapper = jsonMapper;
        this.settings = properties.support();
        this.api = createClient(settings);
        if (!isTurnedOn()) {
            log.info("AI_API_KEY is not set, so support answers will use templates");
        }
    }

    /** @return empty if AI is turned off, fails, or answers without looking anything up */
    public Optional<String> answer(CurrentUser user, Long orderId, String question) {
        if (!isTurnedOn()) {
            return Optional.empty();
        }
        try {
            return runConversation(user, orderId, question);
        } catch (RuntimeException e) {
            log.warn("AI support failed, so a template answer is used instead", e);
            return Optional.empty();
        }
    }

    private Optional<String> runConversation(CurrentUser user, Long orderId, String question) {
        List<Object> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content", INSTRUCTIONS));
        messages.add(Map.of("role", "user",
                "content", "Order id: " + orderId + "\nCustomer's question: " + question));

        boolean lookedUpFacts = false;
        for (int round = 0; round < MAX_ROUNDS; round++) {
            JsonNode choice = askModel(messages);
            JsonNode reply = choice.path("message");

            if (!reply.path("tool_calls").isEmpty()) {
                messages.add(reply); // unchanged, because Gemini checks a signature inside it
                for (JsonNode call : reply.path("tool_calls")) {
                    ToolResult result = runTool(call.path("function"), user);
                    lookedUpFacts |= result.succeeded();
                    messages.add(Map.of("role", "tool", "tool_call_id", call.path("id").asString(),
                            "content", result.content()));
                }
            } else if (choice.path("finish_reason").asString().equals("stop") && lookedUpFacts) {
                return Optional.of(reply.path("content").asString().trim()).filter(StringUtils::hasText);
            } else {
                // Refused, cut off, or answered without checking the data: not safe to show.
                return Optional.empty();
            }
        }
        return Optional.empty();
    }

    private JsonNode askModel(List<Object> messages) {
        JsonNode response = api.post()
                .uri("/chat/completions")
                .body(Map.of("model", settings.model(), "max_tokens", MAX_TOKENS, "tools", TOOLS, "messages", messages))
                .retrieve()
                .body(JsonNode.class);
        return response.path("choices").path(0);
    }

    private record ToolResult(String content, boolean succeeded) {
    }

    private ToolResult runTool(JsonNode function, CurrentUser user) {
        try {
            JsonNode arguments = jsonMapper.readTree(function.path("arguments").asString());
            Long orderId = Long.valueOf(arguments.path("order_id").asString());
            Map<String, Object> facts = tools.run(function.path("name").asString(), orderId, user);
            return new ToolResult(jsonMapper.writeValueAsString(facts), true);
        } catch (ApiException | NumberFormatException | JacksonException e) {
            return new ToolResult("Error: " + e.getMessage(), false);
        }
    }

    private static Map<String, Object> tool(String name, String description) {
        return Map.of("type", "function", "function", Map.of(
                "name", name,
                "description", description,
                "parameters", Map.of(
                        "type", "object",
                        "properties", Map.of("order_id", Map.of("type", "integer")),
                        "required", List.of("order_id"))));
    }

    private boolean isTurnedOn() {
        return StringUtils.hasText(settings.apiKey());
    }

    private static RestClient createClient(AppProperties.Support settings) {
        SimpleClientHttpRequestFactory http = new SimpleClientHttpRequestFactory();
        http.setConnectTimeout(TIMEOUT);
        http.setReadTimeout(TIMEOUT);
        return RestClient.builder()
                .baseUrl(settings.baseUrl())
                .defaultHeader("Authorization", "Bearer " + settings.apiKey())
                .requestFactory(http)
                .build();
    }
}
