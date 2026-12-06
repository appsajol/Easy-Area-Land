package com.example.domain

import com.example.data.MeasurementMode
import com.example.data.MeasurementPoint
import com.example.data.PolygonLayer
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.UUID

/**
 * Pure Kotlin GIS / CAD file codec supporting:
 * - GeoJSON (.geojson)
 * - GPX (.gpx)
 * - KML (.kml)
 * - AutoCAD DXF (.dxf)
 */
object SurveyFileCodec {

    fun exportGeoJson(
        title: String,
        mode: MeasurementMode,
        layers: List<PolygonLayer>,
        pixelsPerFoot: Double = 1.0,
        geoHomography: GeoHomographyTransform? = null,
    ): String {
        val features = JSONArray()
        layers.forEach { layer ->
            val ring = JSONArray()
            val geoPoints = resolveGeoOrFeetPoints(layer, mode, pixelsPerFoot, geoHomography)
            geoPoints.forEach { (xOrLng, yOrLat) ->
                ring.put(JSONArray().put(xOrLng).put(yOrLat))
            }
            if (geoPoints.isNotEmpty()) {
                ring.put(JSONArray().put(geoPoints.first().first).put(geoPoints.first().second))
            }
            val geometry = JSONObject()
                .put("type", "Polygon")
                .put("coordinates", JSONArray().put(ring))
            val props = JSONObject()
                .put("name", layer.name)
                .put("title", title)
                .put("areaSqMeters", layer.areaSqMeters)
                .put("perimeterMeters", layer.perimeterMeters)
                .put("colorHex", layer.colorHex)
                .put("coordinateSpace", if (mode == MeasurementMode.MAP || geoHomography != null) "WGS84" else "LOCAL_FEET")
            features.put(
                JSONObject()
                    .put("type", "Feature")
                    .put("properties", props)
                    .put("geometry", geometry)
            )
        }
        return JSONObject()
            .put("type", "FeatureCollection")
            .put("name", title)
            .put("features", features)
            .toString(2)
    }

    fun exportGpx(
        title: String,
        layers: List<PolygonLayer>,
    ): String {
        val sb = StringBuilder()
        sb.appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
        sb.appendLine("""<gpx version="1.1" creator="Easy Area" xmlns="http://www.topografix.com/GPX/1/1">""")
        sb.appendLine("""  <metadata><name>${escapeXml(title)}</name></metadata>""")
        layers.forEach { layer ->
            sb.appendLine("""  <trk>""")
            sb.appendLine("""    <name>${escapeXml(layer.name)}</name>""")
            sb.appendLine("""    <trkseg>""")
            layer.points.forEach { pt ->
                sb.appendLine(String.format(Locale.US, """      <trkpt lat="%.7f" lon="%.7f"/>""", pt.a, pt.b))
            }
            if (layer.points.size >= 3) {
                val first = layer.points.first()
                sb.appendLine(String.format(Locale.US, """      <trkpt lat="%.7f" lon="%.7f"/>""", first.a, first.b))
            }
            sb.appendLine("""    </trkseg>""")
            sb.appendLine("""  </trk>""")
        }
        sb.appendLine("""</gpx>""")
        return sb.toString()
    }

    fun exportKml(
        title: String,
        layers: List<PolygonLayer>,
    ): String {
        val sb = StringBuilder()
        sb.appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
        sb.appendLine("""<kml xmlns="http://www.opengis.net/kml/2.2">""")
        sb.appendLine("""  <Document>""")
        sb.appendLine("""    <name>${escapeXml(title)}</name>""")
        layers.forEach { layer ->
            sb.appendLine("""    <Placemark>""")
            sb.appendLine("""      <name>${escapeXml(layer.name)}</name>""")
            sb.appendLine("""      <description>${String.format(Locale.US, "Area: %.2f m² | Perimeter: %.2f m", layer.areaSqMeters, layer.perimeterMeters)}</description>""")
            sb.appendLine("""      <Polygon><outerBoundaryIs><LinearRing><coordinates>""")
            val closed = if (layer.points.isNotEmpty()) layer.points + layer.points.first() else emptyList()
            sb.appendLine(
                closed.joinToString(" ") { pt ->
                    String.format(Locale.US, "%.7f,%.7f,0", pt.b, pt.a)
                }
            )
            sb.appendLine("""      </coordinates></LinearRing></outerBoundaryIs></Polygon>""")
            sb.appendLine("""    </Placemark>""")
        }
        sb.appendLine("""  </Document>""")
        sb.appendLine("""</kml>""")
        return sb.toString()
    }

    /**
     * Generates an ASCII AutoCAD DXF (AC1015 / R2000 compatible) file with closed LWPOLYLINEs
     * and TEXT area annotations in local meters (MAP / GeoRef) or feet (IMAGE).
     */
    fun exportDxf(
        title: String,
        mode: MeasurementMode,
        layers: List<PolygonLayer>,
        pixelsPerFoot: Double = 1.0,
        geoHomography: GeoHomographyTransform? = null,
    ): String {
        val sb = StringBuilder()
        sb.appendLine("0\nSECTION\n2\nHEADER\n9\n\$INSUNITS\n70\n${if (mode == MeasurementMode.IMAGE && geoHomography == null) 2 else 6}\n0\nENDSEC")
        sb.appendLine("0\nSECTION\n2\nENTITIES")

        val allGeo = if (mode == MeasurementMode.MAP) {
            layers.flatMap { it.points.map { p -> GeoPoint(p.a, p.b) } }
        } else emptyList()
        val originLat = allGeo.map { it.latitude }.average().takeIf { !it.isNaN() } ?: 0.0
        val originLng = allGeo.map { it.longitude }.average().takeIf { !it.isNaN() } ?: 0.0

        layers.forEachIndexed { idx, layer ->
            val xyList: List<Pair<Double, Double>> = when {
                mode == MeasurementMode.MAP -> layer.points.map {
                    GeoReferencingMath.geoToLocalMeters(GeoPoint(it.a, it.b), originLat, originLng)
                }
                geoHomography != null -> {
                    val geoOriginLat = geoHomography.originLat
                    val geoOriginLng = geoHomography.originLng
                    layer.points.map {
                        val g = geoHomography.pixelToGeo(PlanarPoint(it.a, it.b))
                        GeoReferencingMath.geoToLocalMeters(g, geoOriginLat, geoOriginLng)
                    }
                }
                else -> {
                    val pxFt = pixelsPerFoot.coerceAtLeast(1.0)
                    layer.points.map { (it.a / pxFt) to -(it.b / pxFt) }
                }
            }
            if (xyList.size >= 2) {
                sb.appendLine("0\nLWPOLYLINE")
                sb.appendLine("8\nEASYAREA_PLOT_${idx + 1}")
                sb.appendLine("62\n${(idx % 6) + 1}")
                sb.appendLine("90\n${xyList.size}")
                sb.appendLine("70\n${if (xyList.size >= 3) 1 else 0}")
                xyList.forEach { (x, y) ->
                    sb.appendLine(String.format(Locale.US, "10\n%.4f\n20\n%.4f", x, y))
                }
                val cx = xyList.map { it.first }.average()
                val cy = xyList.map { it.second }.average()
                val shotok = UnitRegistry.convertAreaFromSqMeters(
                    layer.areaSqMeters,
                    UnitRegistry.findAreaUnit("shotok", emptyList()),
                )
                sb.appendLine("0\nTEXT\n8\nEASYAREA_LABELS")
                sb.appendLine(String.format(Locale.US, "10\n%.4f\n20\n%.4f\n40\n1.5\n1\n%s (%.2f Shotok)", cx, cy, layer.name, shotok))
            }
        }
        sb.appendLine("0\nENDSEC\n0\nEOF")
        return sb.toString()
    }

    /**
     * Parses GeoJSON, GPX, or KML into PolygonLayers (GeoPoint latitude=a, longitude=b).
     */
    fun importGeoLayers(rawContent: String, fileNameHint: String = ""): Result<List<PolygonLayer>> {
        val trimmed = rawContent.trim()
        if (trimmed.isBlank()) return Result.failure(IllegalArgumentException("File is empty"))
        return runCatching {
            val layers = when {
                trimmed.startsWith("{") || fileNameHint.endsWith(".geojson", true) || fileNameHint.endsWith(".json", true) ->
                    parseGeoJson(trimmed)
                trimmed.contains("<gpx", ignoreCase = true) || fileNameHint.endsWith(".gpx", true) ->
                    parseGpx(trimmed)
                trimmed.contains("<kml", ignoreCase = true) || fileNameHint.endsWith(".kml", true) ->
                    parseKml(trimmed)
                else -> throw IllegalArgumentException("Unsupported format. Use GeoJSON, GPX, or KML.")
            }
            if (layers.isEmpty()) throw IllegalArgumentException("No valid polygons or tracks found in file.")
            layers
        }
    }

    private fun parseGeoJson(raw: String): List<PolygonLayer> {
        val root = JSONObject(raw)
        val features = when (root.optString("type")) {
            "FeatureCollection" -> root.optJSONArray("features") ?: JSONArray()
            "Feature" -> JSONArray().put(root)
            else -> JSONArray().put(JSONObject().put("geometry", root))
        }
        val out = mutableListOf<PolygonLayer>()
        for (i in 0 until features.length()) {
            val feat = features.optJSONObject(i) ?: continue
            val geom = feat.optJSONObject("geometry") ?: continue
            val props = feat.optJSONObject("properties")
            val name = props?.optString("name")?.takeIf { it.isNotBlank() } ?: "Imported Plot ${out.size + 1}"
            val color = props?.optString("colorHex")?.takeIf { it.startsWith("#") } ?: "#4F46E5"
            val coordsArray = geom.optJSONArray("coordinates") ?: continue

            val rings: List<JSONArray> = when (geom.optString("type")) {
                "Polygon" -> listOfNotNull(coordsArray.optJSONArray(0))
                "MultiPolygon" -> (0 until coordsArray.length()).mapNotNull {
                    coordsArray.optJSONArray(it)?.optJSONArray(0)
                }
                "LineString" -> listOf(coordsArray)
                else -> emptyList()
            }
            rings.forEach { ring ->
                val pts = mutableListOf<GeoPoint>()
                for (j in 0 until ring.length()) {
                    val pair = ring.optJSONArray(j) ?: continue
                    if (pair.length() >= 2) {
                        pts.add(GeoPoint(latitude = pair.getDouble(1), longitude = pair.getDouble(0)))
                    }
                }
                if (pts.size >= 4 && GeoMath.haversineDistanceMeters(pts.first(), pts.last()) < 0.05) {
                    pts.removeAt(pts.lastIndex)
                }
                if (pts.size >= 3) {
                    out.add(buildGeoLayer(name, color, pts))
                }
            }
        }
        return out
    }

    private fun parseGpx(raw: String): List<PolygonLayer> {
        val out = mutableListOf<PolygonLayer>()
        val blockRegex = Regex("<(?:trk|rte)[^>]*>(.*?)</(?:trk|rte)>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        val nameRegex = Regex("<name>(.*?)</name>", RegexOption.IGNORE_CASE)
        val ptRegex = Regex("""<(?:trkpt|rtept|wpt)[^>]*lat=["']([^"']+)["'][^>]*lon=["']([^"']+)["']""", RegexOption.IGNORE_CASE)

        val blocks = blockRegex.findAll(raw).toList()
        if (blocks.isNotEmpty()) {
            blocks.forEach { match ->
                val body = match.groupValues[1]
                val name = nameRegex.find(body)?.groupValues?.getOrNull(1)?.trim()?.ifBlank { null }
                    ?: "GPX Plot ${out.size + 1}"
                val pts = ptRegex.findAll(body).mapNotNull { m ->
                    val lat = m.groupValues[1].toDoubleOrNull()
                    val lon = m.groupValues[2].toDoubleOrNull()
                    if (lat != null && lon != null) GeoPoint(lat, lon) else null
                }.toMutableList()
                if (pts.size >= 4 && GeoMath.haversineDistanceMeters(pts.first(), pts.last()) < 0.05) {
                    pts.removeAt(pts.lastIndex)
                }
                if (pts.size >= 3) out.add(buildGeoLayer(name, "#059669", pts))
            }
        } else {
            val pts = ptRegex.findAll(raw).mapNotNull { m ->
                val lat = m.groupValues[1].toDoubleOrNull()
                val lon = m.groupValues[2].toDoubleOrNull()
                if (lat != null && lon != null) GeoPoint(lat, lon) else null
            }.toMutableList()
            if (pts.size >= 3) out.add(buildGeoLayer("GPX Survey", "#059669", pts))
        }
        return out
    }

    private fun parseKml(raw: String): List<PolygonLayer> {
        val out = mutableListOf<PolygonLayer>()
        val placemarkRegex = Regex("<Placemark[^>]*>(.*?)</Placemark>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        val nameRegex = Regex("<name>(.*?)</name>", RegexOption.IGNORE_CASE)
        val coordsRegex = Regex("<coordinates[^>]*>(.*?)</coordinates>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))

        val placemarks = placemarkRegex.findAll(raw).toList()
        val bodies = if (placemarks.isNotEmpty()) placemarks.map { it.groupValues[1] } else listOf(raw)
        bodies.forEach { body ->
            val name = nameRegex.find(body)?.groupValues?.getOrNull(1)?.trim()?.ifBlank { null }
                ?: "KML Plot ${out.size + 1}"
            coordsRegex.findAll(body).forEach { cMatch ->
                val tokens = cMatch.groupValues[1].trim().split(Regex("\\s+"))
                val pts = tokens.mapNotNull { tok ->
                    val parts = tok.split(",")
                    if (parts.size >= 2) {
                        val lng = parts[0].toDoubleOrNull()
                        val lat = parts[1].toDoubleOrNull()
                        if (lat != null && lng != null) GeoPoint(lat, lng) else null
                    } else null
                }.toMutableList()
                if (pts.size >= 4 && GeoMath.haversineDistanceMeters(pts.first(), pts.last()) < 0.05) {
                    pts.removeAt(pts.lastIndex)
                }
                if (pts.size >= 3) out.add(buildGeoLayer(name, "#D97706", pts))
            }
        }
        return out
    }

    private fun buildGeoLayer(name: String, colorHex: String, pts: List<GeoPoint>): PolygonLayer =
        PolygonLayer(
            id = "imp_${UUID.randomUUID().toString().take(8)}",
            name = name,
            colorHex = colorHex,
            areaSqMeters = GeoMath.sphericalPolygonAreaSqMeters(pts),
            perimeterMeters = GeoMath.polygonPerimeterMeters(pts),
            points = pts.map { MeasurementPoint(it.latitude, it.longitude) },
        )

    private fun resolveGeoOrFeetPoints(
        layer: PolygonLayer,
        mode: MeasurementMode,
        pixelsPerFoot: Double,
        geoHomography: GeoHomographyTransform?,
    ): List<Pair<Double, Double>> = when {
        mode == MeasurementMode.MAP -> layer.points.map { it.b to it.a } // [lng, lat]
        geoHomography != null -> layer.points.map {
            val g = geoHomography.pixelToGeo(PlanarPoint(it.a, it.b))
            g.longitude to g.latitude
        }
        else -> {
            val scale = pixelsPerFoot.coerceAtLeast(1.0)
            layer.points.map { (it.a / scale) to (it.b / scale) }
        }
    }

    private fun escapeXml(input: String): String = input
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}
