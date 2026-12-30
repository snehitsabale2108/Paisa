package com.paisa.ml;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.paisa.common.ApiException;
import com.paisa.config.PaisaProperties;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * Talks to the Python ML service. When it is not running, the calls that improve the app return empty and the app
 * carries on without them. Only file reading and reports need it.
 */
@Service
public class MlClient {

    private static final Logger log = LoggerFactory.getLogger(MlClient.class);
    private static final String OFFLINE = "The smart service is not running. Start the ml-service and try again.";

    private final RestClient http;
    private final ObjectMapper json;

    public MlClient(RestClient.Builder builder, PaisaProperties props, ObjectMapper json) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(1500);
        factory.setReadTimeout(60_000);
        this.http = builder.baseUrl(props.mlUrl()).defaultHeader("X-Paisa-Key", props.mlKey()).requestFactory(factory).build();
        this.json = json;
    }

    public record Item(String text, String type) {
    }

    public record Correction(String text, String category) {
    }

    public record Guess(String category, double confidence, String source) {
    }

    public record Guesses(String version, List<Guess> results) {
    }

    public record Series(String category, List<Double> values) {
    }

    public record Forecast(String category, double amount, double low, double high, String method,
                           @JsonProperty("months_used") int monthsUsed) {
    }

    public record Forecasts(String version, List<Forecast> results) {
    }

    public record Row(Long id, String category, String merchant, double amount, String date) {
    }

    public record Hit(Long id, double score, String reason, String method) {
    }

    public record Hits(List<Hit> results) {
    }

    public record StatementRow(String date, String note, String merchant, double amount, String type) {
    }

    public record Statement(List<StatementRow> rows) {
    }

    public record Receipt(Double amount, String date, String merchant, String category, List<String> lines) {
    }

    public Optional<Guesses> categorize(List<Item> items, List<Correction> corrections) {
        return attempt("/categorize", Map.of("items", items, "corrections", corrections), Guesses.class);
    }

    public Optional<Forecasts> forecast(int month, List<Series> series) {
        return attempt("/forecast", Map.of("month", month, "series", series), Forecasts.class);
    }

    public Optional<Hits> anomalies(List<Row> rows) {
        return attempt("/anomaly", Map.of("transactions", rows), Hits.class);
    }

    public Statement statement(String filename, byte[] data, String password) {
        return upload("/statement", filename, data, password, Statement.class);
    }

    public Receipt receipt(String filename, byte[] data) {
        return upload("/receipt", filename, data, "", Receipt.class);
    }

    public byte[] report(String kind, Map<String, Object> content) {
        return required(() -> http.post().uri("/report/" + kind).contentType(MediaType.APPLICATION_JSON).body(content)
                .retrieve().body(byte[].class));
    }

    public Optional<JsonNode> metrics() {
        try {
            return Optional.ofNullable(http.get().uri("/metrics").retrieve().body(JsonNode.class));
        } catch (RestClientException e) {
            return Optional.empty();
        }
    }

    public JsonNode retrain(List<Correction> corrections) {
        return required(() -> http.post().uri("/retrain").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("corrections", corrections)).retrieve().body(JsonNode.class));
    }

    private <T> Optional<T> attempt(String path, Object body, Class<T> type) {
        try {
            return Optional.ofNullable(http.post().uri(path).contentType(MediaType.APPLICATION_JSON).body(body)
                    .retrieve().body(type));
        } catch (RestClientException e) {
            log.warn("ML service did not answer {}: {}", path, e.getMessage());
            return Optional.empty();
        }
    }

    private <T> T upload(String path, String filename, byte[] data, String password, Class<T> type) {
        MultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
        form.add("file", new ByteArrayResource(data) {
            @Override
            public String getFilename() {
                return filename;
            }
        });
        form.add("password", password == null ? "" : password);
        return required(() -> http.post().uri(path).contentType(MediaType.MULTIPART_FORM_DATA).body(form)
                .retrieve().body(type));
    }

    private interface Call<T> {
        T run();
    }

    private <T> T required(Call<T> call) {
        try {
            return call.run();
        } catch (RestClientResponseException e) {
            throw new ApiException(e.getStatusCode().value() == 422 ? 422 : 503, detail(e));
        } catch (RestClientException e) {
            throw new ApiException(503, OFFLINE);
        }
    }

    private String detail(RestClientResponseException e) {
        try {
            JsonNode detail = json.readTree(e.getResponseBodyAsString()).path("detail");
            if (detail.isTextual() && e.getStatusCode().value() == 422) {
                return detail.asText();
            }
        } catch (Exception ignored) {
            // not JSON, use the general message
        }
        log.warn("ML service answered {}", e.getStatusCode().value());
        return "The smart service had a problem. Check its window for the reason.";
    }
}
