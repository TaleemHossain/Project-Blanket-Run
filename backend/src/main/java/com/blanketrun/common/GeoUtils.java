package com.blanketrun.common;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Geospatial helpers: Haversine distance and 4-char geohash 3x3 neighborhood expansion.
 */
public final class GeoUtils {

    private static final double EARTH_RADIUS_KM = 6371.0;
    private static final double KM_TO_MILES = 0.621371;

    private GeoUtils() {
    }

    public static double distanceKm(Double lat1, Double lon1, Double lat2, Double lon2) {
        if (lat1 == null || lon1 == null || lat2 == null || lon2 == null) {
            return 0.0;
        }
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return EARTH_RADIUS_KM * c;
    }

    public static String formatMiles(Double lat1, Double lon1, Double lat2, Double lon2) {
        if (lat1 == null || lon1 == null || lat2 == null || lon2 == null) {
            return "Nearby";
        }
        double miles = distanceKm(lat1, lon1, lat2, lon2) * KM_TO_MILES;
        return String.format(Locale.US, "%.1f mi", miles);
    }

    /**
     * Returns the center 4-char geohash plus its 8 surrounding cells (~40km x 20km cell grid)
     * so nearby queries across geohash boundaries do not miss close items.
     */
    public static List<String> neighborGeohashes4(double latitude, double longitude) {
        double latStep = 0.17578125; // 180 / 1024
        double lonStep = 0.3515625;  // 360 / 1024
        Set<String> hashes = new LinkedHashSet<>();
        for (int dLat = -1; dLat <= 1; dLat++) {
            for (int dLon = -1; dLon <= 1; dLon++) {
                double nLat = Math.max(-89.9, Math.min(89.9, latitude + dLat * latStep));
                double nLon = ((longitude + dLon * lonStep + 540.0) % 360.0) - 180.0;
                hashes.add(GeohashUtil.encode(nLat, nLon, 4));
            }
        }
        return List.copyOf(hashes);
    }
}
