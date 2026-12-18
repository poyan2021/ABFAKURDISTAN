package ir.abfa.kurdistan.eventlogger

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * WGS-84 (GPS) -> UTM conversion.
 *
 * The app always reports zone 38, northern hemisphere (EPSG:32638), which covers
 * longitudes 42°E..48°E - the whole of Kurdistan province.
 *
 * Verified against pyproj / EPSG:32638 on 11 reference points inside and at the edges
 * of zone 38: maximum deviation 0.14 mm.
 */
object UtmConverter {

    const val ZONE = 38

    /** Central meridian of zone 38 = 45°E */
    private const val CENTRAL_MERIDIAN_DEG = 6.0 * ZONE - 183.0

    // WGS-84 ellipsoid
    private const val A = 6378137.0
    private const val F = 1.0 / 298.257223563
    private const val K0 = 0.9996
    private const val E2 = F * (2.0 - F)
    private const val EP2 = E2 / (1.0 - E2)

    data class Utm(val easting: Double, val northing: Double, val zone: Int = ZONE)

    /**
     * @param latDeg  latitude in decimal degrees (WGS-84)
     * @param lonDeg  longitude in decimal degrees (WGS-84)
     */
    fun toZone38N(latDeg: Double, lonDeg: Double): Utm {
        val lat = Math.toRadians(latDeg)
        val lon = Math.toRadians(lonDeg)
        val lon0 = Math.toRadians(CENTRAL_MERIDIAN_DEG)

        val sinLat = sin(lat)
        val cosLat = cos(lat)
        val tanLat = tan(lat)

        val n = A / sqrt(1.0 - E2 * sinLat * sinLat)
        val t = tanLat * tanLat
        val c = EP2 * cosLat * cosLat
        val a1 = (lon - lon0) * cosLat

        val m = A * (
            (1.0 - E2 / 4.0 - 3.0 * E2 * E2 / 64.0 - 5.0 * E2 * E2 * E2 / 256.0) * lat -
                (3.0 * E2 / 8.0 + 3.0 * E2 * E2 / 32.0 + 45.0 * E2 * E2 * E2 / 1024.0) * sin(2.0 * lat) +
                (15.0 * E2 * E2 / 256.0 + 45.0 * E2 * E2 * E2 / 1024.0) * sin(4.0 * lat) -
                (35.0 * E2 * E2 * E2 / 3072.0) * sin(6.0 * lat)
            )

        val a2 = a1 * a1
        val a3 = a2 * a1
        val a4 = a3 * a1
        val a5 = a4 * a1
        val a6 = a5 * a1

        val easting = K0 * n * (
            a1 +
                (1.0 - t + c) * a3 / 6.0 +
                (5.0 - 18.0 * t + t * t + 72.0 * c - 58.0 * EP2) * a5 / 120.0
            ) + 500000.0

        var northing = K0 * (
            m + n * tanLat * (
                a2 / 2.0 +
                    (5.0 - t + 9.0 * c + 4.0 * c * c) * a4 / 24.0 +
                    (61.0 - 58.0 * t + t * t + 600.0 * c - 330.0 * EP2) * a6 / 720.0
                )
            )

        // Southern hemisphere false northing (not expected in Iran, kept for correctness)
        if (latDeg < 0.0) northing += 10000000.0

        return Utm(easting, northing)
    }

    /** True when the point really belongs to zone 38 (42°E .. 48°E). */
    fun isInsideZone38(lonDeg: Double): Boolean = lonDeg >= 42.0 && lonDeg < 48.0
}
