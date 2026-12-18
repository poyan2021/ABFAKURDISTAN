package ir.abfa.kurdistan.eventlogger

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Builds the Excel file requested by the client:
 * exactly five columns - X, Y (UTM zone 38 N), pipe material, pipe size, recorder name.
 */
object ExcelExporter {

    const val MIME_XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

    private val HEADERS = listOf(
        "X (UTM Zone 38N)",
        "Y (UTM Zone 38N)",
        "جنس لوله",
        "سایز لوله (mm)",
        "نام ثبت\u200Cکننده"
    )

    /**
     * Writes the points to a new .xlsx file inside the app's export folder and returns it.
     */
    fun export(context: Context, points: List<PipePoint>): File {
        val rows = points.map { point ->
            // a plain size such as "110" becomes a real number, anything else stays text
            val sizeCell = point.size.toLongOrNull()
                ?.let { XlsxWriter.Cell.Whole(it) }
                ?: XlsxWriter.Cell.Text(point.size)

            listOf(
                XlsxWriter.Cell.Num(point.easting),
                XlsxWriter.Cell.Num(point.northing),
                XlsxWriter.Cell.Text(point.material),
                sizeCell,
                XlsxWriter.Cell.Text(point.recorder)
            )
        }

        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val target = File(exportDir(context), "AbfaKurdistan_Points_$stamp.xlsx")
        XlsxWriter.write(target, "Points", HEADERS, rows)
        return target
    }

    /**
     * app-private external folder (visible at Android/data/<package>/files/exports),
     * falling back to internal storage when no external storage is mounted.
     */
    fun exportDir(context: Context): File {
        val base = context.getExternalFilesDir(null) ?: context.filesDir
        val dir = File(base, "exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }
}
