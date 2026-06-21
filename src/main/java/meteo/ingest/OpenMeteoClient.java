package meteo.ingest;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import meteo.model.HourlySeries;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class OpenMeteoClient {

    private static final Logger LOG = LoggerFactory.getLogger(OpenMeteoClient.class);
    private static final String ENDPOINT = "https://archive-api.open-meteo.com/v1/archive";
    private static final int TOO_MANY_REQUESTS = 429;
    private static final int MAX_RETRIES = 5;
    private static final Duration RATE_LIMIT_PAUSE = Duration.ofSeconds(65);
    private static final List<String> VARIABLES = List.of(
            "temperature_2m",
            "relative_humidity_2m",
            "surface_pressure",
            "wind_speed_10m",
            "precipitation",
            "cloud_cover");

    private final HttpClient httpClient;
    private final ObjectMapper mapper;

    public OpenMeteoClient() {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(30))
                .build();
        this.mapper = new ObjectMapper();
    }

    public HourlySeries fetch(double latitude, double longitude, String timezone, LocalDate start, LocalDate end) {
        String body = request(buildUri(latitude, longitude, timezone, start, end));
        return parse(body);
    }

    private URI buildUri(double latitude, double longitude, String timezone, LocalDate start, LocalDate end) {
        String query = "latitude=" + latitude
                + "&longitude=" + longitude
                + "&start_date=" + start
                + "&end_date=" + end
                + "&hourly=" + String.join(",", VARIABLES)
                + "&timezone=" + URLEncoder.encode(timezone, StandardCharsets.UTF_8);
        return URI.create(ENDPOINT + "?" + query);
    }

    private String request(URI uri) {
        HttpRequest httpRequest = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofMinutes(2))
                .header("Accept", "application/json")
                .GET()
                .build();
        try {
            for (int attempt = 1; ; attempt++) {
                HttpResponse<String> response = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() == 200) {
                    return response.body();
                }
                if (response.statusCode() == TOO_MANY_REQUESTS && attempt <= MAX_RETRIES) {
                    LOG.warn("Достигнут лимит запросов Open-Meteo, ожидание {} с (попытка {}/{})",
                            RATE_LIMIT_PAUSE.toSeconds(), attempt, MAX_RETRIES);
                    Thread.sleep(RATE_LIMIT_PAUSE);
                    continue;
                }
                throw new IngestException("Open-Meteo вернул код " + response.statusCode() + ": " + response.body());
            }
        } catch (IOException e) {
            throw new IngestException("Ошибка обращения к Open-Meteo: " + uri, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IngestException("Запрос к Open-Meteo прерван", e);
        }
    }

    private HourlySeries parse(String body) {
        try {
            JsonNode root = mapper.readTree(body);
            JsonNode hourly = root.get("hourly");
            if (hourly == null || hourly.get("time") == null) {
                throw new IngestException("Ответ Open-Meteo не содержит почасовых данных");
            }
            JsonNode timeNode = hourly.get("time");
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");
            List<LocalDateTime> times = new ArrayList<>(timeNode.size());
            for (JsonNode t : timeNode) {
                times.add(LocalDateTime.parse(t.asText(), formatter));
            }
            return new HourlySeries(
                    times,
                    column(hourly, "temperature_2m", times.size()),
                    column(hourly, "relative_humidity_2m", times.size()),
                    column(hourly, "surface_pressure", times.size()),
                    column(hourly, "wind_speed_10m", times.size()),
                    column(hourly, "precipitation", times.size()),
                    column(hourly, "cloud_cover", times.size()));
        } catch (IOException e) {
            throw new IngestException("Не удалось разобрать ответ Open-Meteo", e);
        }
    }

    private double[] column(JsonNode hourly, String name, int size) {
        JsonNode array = hourly.get(name);
        double[] values = new double[size];
        for (int i = 0; i < size; i++) {
            JsonNode element = array == null ? null : array.get(i);
            values[i] = (element == null || element.isNull()) ? Double.NaN : element.asDouble();
        }
        return values;
    }
}
