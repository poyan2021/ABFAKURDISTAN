package ir.abfa.kurdistan.eventlogger

import org.osmdroid.tileprovider.tilesource.ITileSource
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.MapTileIndex

/**
 * Free base maps used by the app. No API key and no account are required.
 *
 * Esri's ArcGIS Online tiles use the z/y/x order (not z/x/y like OSM), which is why
 * [getTileURLString] is overridden for them.
 *
 * Attribution is shown in the UI, as the providers' terms require.
 */
object MapLayers {

    const val OSM = 0
    const val SATELLITE = 1
    const val HYBRID = 2
    const val TOPO = 3

    /** Standard OpenStreetMap raster tiles. */
    val osm: ITileSource = TileSourceFactory.MAPNIK

    /** Esri World Imagery (satellite / aerial). */
    val esriImagery: OnlineTileSourceBase = object : OnlineTileSourceBase(
        "EsriWorldImagery",
        0,
        19,
        256,
        "",
        arrayOf("https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/")
    ) {
        override fun getTileURLString(pMapTileIndex: Long): String =
            baseUrl +
                MapTileIndex.getZoom(pMapTileIndex) + "/" +
                MapTileIndex.getY(pMapTileIndex) + "/" +
                MapTileIndex.getX(pMapTileIndex)
    }

    /** Transparent street / place labels drawn on top of the satellite imagery. */
    val esriLabels: OnlineTileSourceBase = object : OnlineTileSourceBase(
        "EsriBoundariesPlaces",
        0,
        19,
        256,
        "",
        arrayOf("https://server.arcgisonline.com/ArcGIS/rest/services/Reference/World_Boundaries_and_Places/MapServer/tile/")
    ) {
        override fun getTileURLString(pMapTileIndex: Long): String =
            baseUrl +
                MapTileIndex.getZoom(pMapTileIndex) + "/" +
                MapTileIndex.getY(pMapTileIndex) + "/" +
                MapTileIndex.getX(pMapTileIndex)
    }

    /** Topographic map (contour lines), handy in mountainous parts of the province. */
    val openTopo: ITileSource = XYTileSource(
        "OpenTopoMap",
        0,
        17,
        256,
        ".png",
        arrayOf(
            "https://a.tile.opentopomap.org/",
            "https://b.tile.opentopomap.org/",
            "https://c.tile.opentopomap.org/"
        )
    )
}
