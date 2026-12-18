package com.blanketrun.common;

/**
 * Lightweight base-32 Geohash encoder for location indexing in DynamoDB.
 */
public final class GeohashUtil {

    private static final char[] BASE32 = "0123456789bcdefghjkmnpqrstuvwxyz".toCharArray();

    private GeohashUtil() {
    }

    public static String encode(Double latitude, Double longitude, int precision) {
        if (latitude == null || longitude == null) {
            return "0000";
        }
        double minLat = -90.0, maxLat = 90.0;
        double minLon = -180.0, maxLon = 180.0;
        boolean isEven = true;
        int bit = 0;
        int ch = 0;
        StringBuilder geohash = new StringBuilder(precision);

        while (geohash.length() < precision) {
            double mid;
            if (isEven) {
                mid = (minLon + maxLon) / 2.0;
                if (longitude >= mid) {
                    ch |= (1 << (4 - bit));
                    minLon = mid;
                } else {
                    maxLon = mid;
                }
            } else {
                mid = (minLat + maxLat) / 2.0;
                if (latitude >= mid) {
                    ch |= (1 << (4 - bit));
                    minLat = mid;
                } else {
                    maxLat = mid;
                }
            }
            isEven = !isEven;
            if (bit < 4) {
                bit++;
            } else {
                geohash.append(BASE32[ch]);
                bit = 0;
                ch = 0;
            }
        }
        return geohash.toString();
    }
}
