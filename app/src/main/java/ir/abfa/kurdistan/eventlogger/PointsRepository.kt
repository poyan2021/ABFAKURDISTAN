package ir.abfa.kurdistan.eventlogger

import android.content.Context
import android.util.Log
import org.json.JSONArray
import java.io.File

/**
 * Stores the recorded points in a small JSON file inside the app's private storage,
 * so nothing is lost when the app is closed.
 */
class PointsRepository(context: Context) {

    private val file = File(context.filesDir, FILE_NAME)

    fun load(): List<PipePoint> {
        if (!file.exists()) return emptyList()
        return try {
            val array = JSONArray(file.readText(Charsets.UTF_8))
            val result = ArrayList<PipePoint>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                result.add(PipePoint.fromJson(obj))
            }
            result
        } catch (e: Exception) {
            Log.e(TAG, "Could not read points file", e)
            emptyList()
        }
    }

    fun save(points: List<PipePoint>) {
        try {
            val array = JSONArray()
            points.forEach { array.put(it.toJson()) }
            file.writeText(array.toString(), Charsets.UTF_8)
        } catch (e: Exception) {
            Log.e(TAG, "Could not write points file", e)
        }
    }

    companion object {
        private const val TAG = "PointsRepository"
        private const val FILE_NAME = "points.json"
    }
}
