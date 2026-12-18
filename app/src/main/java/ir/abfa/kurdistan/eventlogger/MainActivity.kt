package ir.abfa.kurdistan.eventlogger

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import ir.abfa.kurdistan.eventlogger.databinding.ActivityMainBinding
import ir.abfa.kurdistan.eventlogger.databinding.DialogPointBinding
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.MapTileProviderBasic
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.TilesOverlay
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay
import java.io.File
import java.util.Locale
import kotlin.math.cos

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var repository: PointsRepository

    private val points = mutableListOf<PipePoint>()
    private val savedMarkers = mutableListOf<Marker>()

    private var myLocationOverlay: MyLocationNewOverlay? = null
    private var labelsOverlay: TilesOverlay? = null
    private var draftMarker: Marker? = null

    private var stepMeters = 1.0
    private var currentLayer = MapLayers.OSM

    private val preferences: SharedPreferences by lazy {
        getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            enableMyLocationOverlay()
        } else {
            toast(getString(R.string.msg_permission_needed))
        }
    }

    // ------------------------------------------------------------- lifecycle

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureOsmdroid()

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        repository = PointsRepository(this)
        points.addAll(repository.load())

        setupMap()
        setupButtons()
        refreshSavedMarkers()
        updateCounter()

        if (hasLocationPermission()) {
            enableMyLocationOverlay()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    override fun onResume() {
        super.onResume()
        binding.map.onResume()
        reloadPoints()
        updateAccuracy()
    }

    override fun onPause() {
        binding.map.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        myLocationOverlay?.disableMyLocation()
        binding.map.onDetach()
        super.onDestroy()
    }

    // ------------------------------------------------------------- map setup

    private fun configureOsmdroid() {
        val configuration = Configuration.getInstance()
        configuration.load(this, getSharedPreferences(OSMDROID_PREFS, Context.MODE_PRIVATE))
        // OpenStreetMap's tile policy requires a unique user agent.
        configuration.userAgentValue = packageName

        val basePath = File(getExternalFilesDir(null) ?: filesDir, "osmdroid")
        val cachePath = File(basePath, "tiles")
        if (!cachePath.exists()) cachePath.mkdirs()
        configuration.osmdroidBasePath = basePath
        configuration.osmdroidTileCache = cachePath
    }

    private fun setupMap() {
        val map = binding.map
        map.setTileSource(MapLayers.osm)
        map.setMultiTouchControls(true)
        map.setUseDataConnection(true)
        map.zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
        map.setMinZoomLevel(4.0)
        map.setMaxZoomLevel(21.0)
        map.controller.setZoom(START_ZOOM)
        map.controller.setCenter(SANANDAJ_CENTER)

        // A single tap on the map creates or moves the editable point.
        val eventsOverlay = MapEventsOverlay(object : MapEventsReceiver {
            override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean {
                if (p != null) placeDraftMarker(GeoPoint(p.latitude, p.longitude))
                return true
            }

            override fun longPressHelper(p: GeoPoint?): Boolean = false
        })
        map.overlays.add(eventsOverlay)

        updateAttribution()
    }

    private fun setupButtons() {
        binding.btnLayer.setOnClickListener { showLayerDialog() }
        binding.btnZoomIn.setOnClickListener { binding.map.controller.zoomIn() }
        binding.btnZoomOut.setOnClickListener { binding.map.controller.zoomOut() }

        binding.btnMyLocation.setOnClickListener { goToMyLocation() }
        binding.btnPointCenter.setOnClickListener {
            val center = binding.map.mapCenter
            placeDraftMarker(GeoPoint(center.latitude, center.longitude))
        }
        binding.btnSavePoint.setOnClickListener { showSaveDialog() }
        binding.btnExport.setOnClickListener { exportAndShare(auto = false) }
        binding.btnList.setOnClickListener {
            startActivity(Intent(this, PointsActivity::class.java))
        }

        binding.toggleStep.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            stepMeters = when (checkedId) {
                R.id.btnStep1 -> 1.0
                R.id.btnStep5 -> 5.0
                else -> 10.0
            }
        }

        binding.btnUp.setOnClickListener { nudgeDraft(0.0, stepMeters) }
        binding.btnDown.setOnClickListener { nudgeDraft(0.0, -stepMeters) }
        binding.btnRight.setOnClickListener { nudgeDraft(stepMeters, 0.0) }
        binding.btnLeft.setOnClickListener { nudgeDraft(-stepMeters, 0.0) }
    }

    private fun showLayerDialog() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.choose_base_layer)
            .setSingleChoiceItems(R.array.base_layers, currentLayer) { dialog, which ->
                applyLayer(which)
                dialog.dismiss()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun applyLayer(layer: Int) {
        currentLayer = layer
        val map = binding.map

        labelsOverlay?.let { overlay ->
            map.overlays.remove(overlay)
            overlay.onDetach(map)
        }
        labelsOverlay = null

        when (layer) {
            MapLayers.SATELLITE -> map.setTileSource(MapLayers.esriImagery)

            MapLayers.HYBRID -> {
                map.setTileSource(MapLayers.esriImagery)
                val provider = MapTileProviderBasic(applicationContext, MapLayers.esriLabels)
                val overlay = TilesOverlay(provider, applicationContext)
                overlay.setLoadingBackgroundColor(Color.TRANSPARENT)
                overlay.setLoadingLineColor(Color.TRANSPARENT)
                map.overlays.add(0, overlay)
                labelsOverlay = overlay
            }

            MapLayers.TOPO -> map.setTileSource(MapLayers.openTopo)

            else -> map.setTileSource(MapLayers.osm)
        }

        updateAttribution()
        map.invalidate()
    }

    private fun updateAttribution() {
        binding.tvAttribution.setText(
            when (currentLayer) {
                MapLayers.SATELLITE -> R.string.attr_esri
                MapLayers.HYBRID -> R.string.attr_esri_hybrid
                MapLayers.TOPO -> R.string.attr_topo
                else -> R.string.attr_osm
            }
        )
    }

    // ------------------------------------------------------------- location

    private fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    private fun enableMyLocationOverlay() {
        if (myLocationOverlay != null || !hasLocationPermission()) return

        val provider = GpsMyLocationProvider(applicationContext)
        provider.locationUpdateMinTime = 1000L
        provider.locationUpdateMinDistance = 0f

        val overlay = MyLocationNewOverlay(provider, binding.map)
        overlay.enableMyLocation()
        binding.map.overlays.add(overlay)
        myLocationOverlay = overlay

        overlay.runOnFirstFix {
            runOnUiThread {
                updateAccuracy()
                binding.map.invalidate()
            }
        }
    }

    private fun goToMyLocation() {
        if (!hasLocationPermission()) {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
            return
        }

        enableMyLocationOverlay()
        val location = myLocationOverlay?.myLocation
        if (location == null) {
            toast(getString(R.string.msg_waiting_fix))
            return
        }

        val point = GeoPoint(location.latitude, location.longitude)
        binding.map.controller.setZoom(MY_LOCATION_ZOOM)
        binding.map.controller.animateTo(point)
        placeDraftMarker(point)
        updateAccuracy()
    }

    private fun updateAccuracy() {
        val location = myLocationOverlay?.myLocationProvider?.lastKnownLocation
        binding.tvAccuracy.text = if (location == null) {
            getString(R.string.accuracy_unknown)
        } else {
            getString(R.string.accuracy_fmt, String.format(Locale.US, "%.0f", location.accuracy))
        }
    }

    // ------------------------------------------------------------- the point being edited

    private fun placeDraftMarker(position: GeoPoint) {
        val marker = draftMarker ?: createDraftMarker()
        marker.position = position
        binding.layoutFineTune.visibility = View.VISIBLE
        binding.map.invalidate()
        updateCoordinateReadout(position)
    }

    /** The orange, draggable marker that represents the point currently being recorded. */
    private fun createDraftMarker(): Marker {
        val marker = Marker(binding.map)
        marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
        marker.isDraggable = true
        marker.title = getString(R.string.draft_marker_title)
        marker.icon = ContextCompat.getDrawable(this, R.drawable.ic_pin_draft)
        marker.setOnMarkerClickListener { _, _ -> true }
        marker.setOnMarkerDragListener(object : Marker.OnMarkerDragListener {
            override fun onMarkerDragStart(dragged: Marker) = Unit

            override fun onMarkerDrag(dragged: Marker) {
                updateCoordinateReadout(dragged.position)
            }

            override fun onMarkerDragEnd(dragged: Marker) {
                updateCoordinateReadout(dragged.position)
            }
        })
        binding.map.overlays.add(marker)
        draftMarker = marker
        return marker
    }

    private fun removeDraftMarker() {
        draftMarker?.let { binding.map.overlays.remove(it) }
        draftMarker = null
        binding.layoutFineTune.visibility = View.GONE
        binding.tvCoords.setText(R.string.coords_empty)
        binding.tvLatLon.text = ""
        binding.map.invalidate()
    }

    /** Moves the editable point by [east]/[north] metres. */
    private fun nudgeDraft(east: Double, north: Double) {
        val marker = draftMarker
        if (marker == null) {
            toast(getString(R.string.msg_no_point))
            return
        }

        val current = marker.position
        val deltaLat = north / METRES_PER_DEGREE_LAT
        val cosLat = cos(Math.toRadians(current.latitude))
        val deltaLon = if (cosLat == 0.0) 0.0 else east / (METRES_PER_DEGREE_LAT * cosLat)

        val moved = GeoPoint(current.latitude + deltaLat, current.longitude + deltaLon)
        marker.position = moved
        binding.map.controller.animateTo(moved)
        binding.map.invalidate()
        updateCoordinateReadout(moved)
    }

    private fun updateCoordinateReadout(position: GeoPoint) {
        val utm = UtmConverter.toZone38N(position.latitude, position.longitude)
        binding.tvCoords.text = getString(
            R.string.coords_fmt,
            format(utm.easting, 2),
            format(utm.northing, 2)
        )
        binding.tvLatLon.text = getString(
            R.string.latlon_fmt,
            format(position.latitude, 6),
            format(position.longitude, 6)
        )
    }

    // ------------------------------------------------------------- saving

    private fun showSaveDialog() {
        val marker = draftMarker
        if (marker == null) {
            toast(getString(R.string.msg_no_point))
            return
        }

        val position = marker.position
        val utm = UtmConverter.toZone38N(position.latitude, position.longitude)

        val dialogBinding = DialogPointBinding.inflate(layoutInflater)
        dialogBinding.tvDialogCoords.text = getString(
            R.string.coords_fmt,
            format(utm.easting, 2),
            format(utm.northing, 2)
        )
        dialogBinding.actMaterial.setSimpleItems(resources.getStringArray(R.array.pipe_materials))
        dialogBinding.actSize.setSimpleItems(resources.getStringArray(R.array.pipe_sizes))
        dialogBinding.etRecorder.setText(preferences.getString(KEY_RECORDER, "").orEmpty())

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.dialog_title)
            .setView(dialogBinding.root)
            .setPositiveButton(R.string.save, null)
            .setNegativeButton(R.string.cancel, null)
            .create()

        dialog.show()
        dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener {
            val material = dialogBinding.actMaterial.text.toString().trim()
            val size = normalizeDigits(dialogBinding.actSize.text.toString().trim())
            val recorder = dialogBinding.etRecorder.text?.toString()?.trim().orEmpty()

            dialogBinding.tilMaterial.error = null
            dialogBinding.tilSize.error = null
            dialogBinding.tilRecorder.error = null

            when {
                material.isEmpty() ->
                    dialogBinding.tilMaterial.error = getString(R.string.err_material)

                size.isEmpty() ->
                    dialogBinding.tilSize.error = getString(R.string.err_size)

                recorder.isEmpty() ->
                    dialogBinding.tilRecorder.error = getString(R.string.err_recorder)

                else -> {
                    savePoint(position, utm, material, size, recorder)
                    dialog.dismiss()
                }
            }
        }
    }

    private fun savePoint(
        position: GeoPoint,
        utm: UtmConverter.Utm,
        material: String,
        size: String,
        recorder: String
    ) {
        points.add(
            PipePoint(
                lat = position.latitude,
                lon = position.longitude,
                easting = utm.easting,
                northing = utm.northing,
                material = material,
                size = size,
                recorder = recorder,
                timestamp = System.currentTimeMillis()
            )
        )
        repository.save(points)
        preferences.edit().putString(KEY_RECORDER, recorder).apply()

        removeDraftMarker()
        refreshSavedMarkers()
        updateCounter()
        toast(getString(R.string.msg_saved_fmt, points.size))

        if (!UtmConverter.isInsideZone38(position.longitude)) {
            toast(getString(R.string.msg_outside_zone))
        }

        if (points.size % EXPORT_EVERY == 0) {
            exportAndShare(auto = true)
        }
    }

    // ------------------------------------------------------------- markers / counters

    private fun reloadPoints() {
        points.clear()
        points.addAll(repository.load())
        refreshSavedMarkers()
        updateCounter()
    }

    private fun refreshSavedMarkers() {
        val map = binding.map
        savedMarkers.forEach { marker ->
            marker.closeInfoWindow()
            map.overlays.remove(marker)
        }
        savedMarkers.clear()

        points.forEachIndexed { index, point ->
            val marker = Marker(map)
            marker.position = GeoPoint(point.lat, point.lon)
            marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            marker.icon = ContextCompat.getDrawable(this, R.drawable.ic_pin_saved)
            marker.title = getString(R.string.marker_title_fmt, index + 1)
            marker.snippet = point.material + " - " + point.size + " - " + point.recorder
            map.overlays.add(marker)
            savedMarkers.add(marker)
        }

        // keep the editable marker on top of the saved ones
        draftMarker?.let { marker ->
            map.overlays.remove(marker)
            map.overlays.add(marker)
        }
        map.invalidate()
    }

    private fun updateCounter() {
        binding.tvCounter.text = getString(R.string.counter_fmt, points.size, EXPORT_EVERY)
    }

    // ------------------------------------------------------------- export

    private fun exportAndShare(auto: Boolean) {
        if (points.isEmpty()) {
            toast(getString(R.string.msg_no_points))
            return
        }

        try {
            val file = ExcelExporter.export(this, points)
            toast(
                if (auto) {
                    getString(R.string.msg_auto_export_fmt, points.size)
                } else {
                    getString(R.string.msg_export_ok_fmt, points.size)
                }
            )
            shareExcel(this, file, points.size)
        } catch (e: Exception) {
            toast(getString(R.string.msg_export_error_fmt, e.message ?: e.javaClass.simpleName))
        }
    }

    // ------------------------------------------------------------- helpers

    private fun format(value: Double, decimals: Int): String =
        String.format(Locale.US, "%.${decimals}f", value)

    /**
     * Persian (۰-۹) and Arabic-Indic (٠-٩) digits typed on a localised keyboard are
     * converted to plain 0-9 so that the size column stays machine readable.
     */
    private fun normalizeDigits(text: String): String {
        val builder = StringBuilder(text.length)
        for (ch in text) {
            val code = ch.code
            builder.append(
                when (code) {
                    in 0x06F0..0x06F9 -> ('0' + (code - 0x06F0)) // Persian
                    in 0x0660..0x0669 -> ('0' + (code - 0x0660)) // Arabic-Indic
                    else -> ch
                }
            )
        }
        return builder.toString()
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    companion object {
        private const val PREFS_NAME = "abfa_prefs"
        private const val OSMDROID_PREFS = "osmdroid_prefs"
        private const val KEY_RECORDER = "recorder_name"

        /** An Excel file is produced automatically after every 10 points. */
        const val EXPORT_EVERY = 10

        private const val START_ZOOM = 14.5
        private const val MY_LOCATION_ZOOM = 19.0
        private const val METRES_PER_DEGREE_LAT = 111320.0

        /** Sanandaj, Kurdistan province, Iran. */
        private val SANANDAJ_CENTER = GeoPoint(35.3119, 46.9988)

        /**
         * Opens the system "share" sheet so the file can be sent with Telegram,
         * Eitaa, Bale, Rubika, WhatsApp, e-mail, Bluetooth ...
         */
        fun shareExcel(activity: AppCompatActivity, file: File, pointCount: Int) {
            val uri = FileProvider.getUriForFile(
                activity,
                activity.packageName + ".fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = ExcelExporter.MIME_XLSX
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, file.name)
                putExtra(
                    Intent.EXTRA_TEXT,
                    activity.getString(R.string.share_text_fmt, pointCount)
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            try {
                activity.startActivity(
                    Intent.createChooser(intent, activity.getString(R.string.share_with))
                )
            } catch (e: ActivityNotFoundException) {
                Toast.makeText(
                    activity,
                    activity.getString(R.string.file_saved_at_fmt, file.absolutePath),
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }
}
