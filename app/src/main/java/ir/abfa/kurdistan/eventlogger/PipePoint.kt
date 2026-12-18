package ir.abfa.kurdistan.eventlogger

import org.json.JSONObject

/**
 * One recorded point.
 *
 * [easting]/[northing] are UTM zone 38 N metres and are stored next to the original
 * latitude/longitude so that nothing is lost if the projection ever changes.
 */
data class PipePoint(
    val lat: Double,
    val lon: Double,
    val easting: Double,
    val northing: Double,
    val material: String,
    val size: String,
    val recorder: String,
    val timestamp: Long
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put(KEY_LAT, lat)
        put(KEY_LON, lon)
        put(KEY_EASTING, easting)
        put(KEY_NORTHING, northing)
        put(KEY_MATERIAL, material)
        put(KEY_SIZE, size)
        put(KEY_RECORDER, recorder)
        put(KEY_TIMESTAMP, timestamp)
    }

    companion object {
        private const val KEY_LAT = "lat"
        private const val KEY_LON = "lon"
        private const val KEY_EASTING = "easting"
        private const val KEY_NORTHING = "northing"
        private const val KEY_MATERIAL = "material"
        private const val KEY_SIZE = "size"
        private const val KEY_RECORDER = "recorder"
        private const val KEY_TIMESTAMP = "timestamp"

        fun fromJson(o: JSONObject): PipePoint = PipePoint(
            lat = o.optDouble(KEY_LAT, 0.0),
            lon = o.optDouble(KEY_LON, 0.0),
            easting = o.optDouble(KEY_EASTING, 0.0),
            northing = o.optDouble(KEY_NORTHING, 0.0),
            material = o.optString(KEY_MATERIAL, ""),
            size = o.optString(KEY_SIZE, ""),
            recorder = o.optString(KEY_RECORDER, ""),
            timestamp = o.optLong(KEY_TIMESTAMP, 0L)
        )
    }
}
