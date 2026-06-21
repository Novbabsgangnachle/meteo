package meteo.etl;

import java.util.List;
import meteo.model.DailyObservation;

public record EtlReport(
        int inputHours,
        int invalidValues,
        int missingValues,
        int interpolatedValues,
        List<DailyObservation> dailyObservations) {

    public int dailyRows() {
        return dailyObservations.size();
    }
}
