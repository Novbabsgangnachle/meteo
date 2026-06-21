package meteo.model;

import java.time.LocalDateTime;

public record IngestionLog(
        int cityId,
        LocalDateTime startedAt,
        LocalDateTime finishedAt,
        String status,
        int rowsLoaded,
        String errorMessage) {
}
