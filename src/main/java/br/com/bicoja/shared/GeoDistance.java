package br.com.bicoja.shared;

/** Distance between two points on Earth (haversine formula). */
public final class GeoDistance {

    private static final double EARTH_RADIUS_METERS = 6_371_000;

    private GeoDistance() {
    }

    public static double meters(double lat1, double lng1, double lat2, double lng2) {
        double sinLat = Math.sin(Math.toRadians(lat2 - lat1) / 2);
        double sinLng = Math.sin(Math.toRadians(lng2 - lng1) / 2);
        double a = sinLat * sinLat
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * sinLng * sinLng;

        return 2 * EARTH_RADIUS_METERS * Math.asin(Math.min(1, Math.sqrt(a)));
    }
}
