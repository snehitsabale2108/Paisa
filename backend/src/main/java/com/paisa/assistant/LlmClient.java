package com.paisa.assistant;

import com.fasterxml.jackson.databind.JsonNode;
import com.paisa.config.PaisaProperties;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** Any language model with an OpenAI-style address, such as Ollama on this computer. Optional. */
@Service
public class LlmClient {

    private static final Logger log = LoggerFactory.getLogger(LlmClient.class);

    private final PaisaProperties props;
    private final RestClient http;

    public LlmClient(RestClient.Builder builder, PaisaProperties props) {
        this.props = props;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(2000);
        factory.setReadTimeout(45_000);
        this.http = builder.requestFactory(factory).build();
    }

    public boolean enabled() {
        return props.aiEnabled();
    }

    public Optional<String> ask(String instructions, String message) {
        if (!enabled()) {
            return Optional.empty();
        }
        try {
            Map<String, Object> body = Map.of("model", props.aiModel(), "temperature", 0.1, "messages", List.of(
                    Map.of("role", "system", "content", instructions),
                    Map.of("role", "user", "content", hideLongNumbers(message))));
            String key = props.aiKey() == null || props.aiKey().isBlank() ? "none" : props.aiKey();
            JsonNode answer = http.post().uri(props.aiUrl() + "/chat/completions").header("Authorization", "Bearer " + key)
                    .contentType(MediaType.APPLICATION_JSON).body(body).retrieve().body(JsonNode.class);
            String text = answer == null ? "" : answer.path("choices").path(0).path("message").path("content").asText("").trim();
            return text.isEmpty() ? Optional.empty() : Optional.of(text);
        } catch (RestClientException e) {
            log.warn("The language model did not answer: {}", e.getMessage());
            return Optional.empty();
        }
    }

    /** Account, card and phone numbers never leave the app. */
    static String hideLongNumbers(String text) {
        return text.replaceAll("\\d(?:[ -]?\\d){7,}", "[hidden]");
    }
}
