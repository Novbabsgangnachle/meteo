package meteo.model;

public record City(int id, String name, double latitude, double longitude, String country, String timezone) {

    public static City unsaved(String name, double latitude, double longitude, String country, String timezone) {
        return new City(0, name, latitude, longitude, country, timezone);
    }
}
