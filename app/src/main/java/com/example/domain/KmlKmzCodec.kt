package com.example.domain

import com.example.data.KmlGeometryType
import com.example.data.KmlPlacemarkOverlay
import com.example.data.MapGroundOverlayModel
import com.example.data.MapOverlaySourceType
import com.example.data.MeasurementPoint
import com.example.data.PolygonLayer
import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.roundToInt

data class ParsedKmlGroundOverlay(
    val name: String,
    val href: String,
    val north: Double,
    val south: Double,
    val east: Double,
    val west: Double,
    val kmlRotationDeg: Double,
    val opacity: Float,
)

data class ParsedKmlDocument(
    val groundOverlays: List<ParsedKmlGroundOverlay>,
    val placemarks: List<KmlPlacemarkOverlay>,
)

object KmlKmzCodec {

    private val DAAG_REGEX = Regex(
        pattern = """(?i)(?:daag|dag|plot|দাগ)\s*[-:#.]?\s*([A-Za-z0-9০-৯/_-]+)""",
    )

    /** Extracts a Daag/Plot number from a KML placemark or layer name when recognizable. */
    fun extractDaagNumber(label: String): String {
        val trimmed = label.trim()
        if (trimmed.isBlank()) return ""
        val match = DAAG_REGEX.find(trimmed)
        if (match != null) return match.groupValues[1].trim()
        if (trimmed.all { it.isDigit() || it in '০'..'৯' } && trimmed.length <= 12) {
            return trimmed
        }
        return ""
    }

    /**
     * Parses a KML XML payload safely (XXE disabled) into raw GroundOverlay descriptors
     * and Placemark geometries (Point, LineString, Polygon).
     */
    fun parseKml(xmlBytes: ByteArray): ParsedKmlDocument {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
            isExpandEntityReferences = false
        }
        val doc = xmlBytes.inputStream().use { factory.newDocumentBuilder().parse(it) }
        doc.documentElement.normalize()

        val groundOverlays = mutableListOf<ParsedKmlGroundOverlay>()
        val overlayNodes = doc.getElementsByTagNameNS("*", "GroundOverlay")
        val fallbackOverlayNodes = if (overlayNodes.length == 0) {
            doc.getElementsByTagName("GroundOverlay")
        } else overlayNodes

        for (i in 0 until fallbackOverlayNodes.length) {
            val el = fallbackOverlayNodes.item(i) as? Element ?: continue
            val latLonBox = firstChildByLocalName(el, "LatLonBox") ?: continue
            val north = childText(latLonBox, "north")?.toDoubleOrNull() ?: continue
            val south = childText(latLonBox, "south")?.toDoubleOrNull() ?: continue
            val east = childText(latLonBox, "east")?.toDoubleOrNull() ?: continue
            val west = childText(latLonBox, "west")?.toDoubleOrNull() ?: continue
            val rotation = childText(latLonBox, "rotation")?.toDoubleOrNull() ?: 0.0
            val name = childText(el, "name")?.trim().orEmpty().ifBlank { "Overlay ${i + 1}" }
            val iconEl = firstChildByLocalName(el, "Icon")
            val href = iconEl?.let { childText(it, "href") }?.trim().orEmpty()
            val colorKml = childText(el, "color")?.trim().orEmpty()
            val (_, alpha) = parseKmlColor(colorKml, defaultHex = "#FFFFFF", defaultAlpha = 0.85f)

            groundOverlays.add(
                ParsedKmlGroundOverlay(
                    name = name,
                    href = href,
                    north = north,
                    south = south,
                    east = east,
                    west = west,
                    kmlRotationDeg = rotation,
                    opacity = alpha,
                )
            )
        }

        val placemarks = mutableListOf<KmlPlacemarkOverlay>()
        val placemarkNodes = doc.getElementsByTagNameNS("*", "Placemark")
        val fallbackPlacemarkNodes = if (placemarkNodes.length == 0) {
            doc.getElementsByTagName("Placemark")
        } else placemarkNodes

        for (i in 0 until fallbackPlacemarkNodes.length) {
            val el = fallbackPlacemarkNodes.item(i) as? Element ?: continue
            val name = childText(el, "name")?.trim().orEmpty().ifBlank { "Feature ${i + 1}" }
            val description = childText(el, "description")?.trim().orEmpty()
            val daag = extractDaagNumber(name)
            val colorHex = extractPlacemarkColorHex(el) ?: "#0EA5E9"

            val polygonEl = findDescendantByLocalName(el, "Polygon")
            val lineStringEl = findDescendantByLocalName(el, "LineString")
            val pointEl = findDescendantByLocalName(el, "Point")

            when {
                polygonEl != null -> {
                    val outerEl = findDescendantByLocalName(polygonEl, "outerBoundaryIs") ?: polygonEl
                    val coordsText = findDescendantByLocalName(outerEl, "coordinates")?.textContent.orEmpty()
                    val pts = parseCoordinatesList(coordsText, dropClosingDuplicate = true)
                    if (pts.size >= 3) {
                        placemarks.add(
                            KmlPlacemarkOverlay(
                                id = "kml_pm_${UUID.randomUUID().toString().take(8)}",
                                name = name,
                                daagNumber = daag,
                                description = description,
                                geometryType = KmlGeometryType.POLYGON,
                                points = pts,
                                colorHex = colorHex,
                            )
                        )
                    }
                }
                lineStringEl != null -> {
                    val coordsText = findDescendantByLocalName(lineStringEl, "coordinates")?.textContent.orEmpty()
                    val pts = parseCoordinatesList(coordsText, dropClosingDuplicate = false)
                    if (pts.size >= 2) {
                        placemarks.add(
                            KmlPlacemarkOverlay(
                                id = "kml_pm_${UUID.randomUUID().toString().take(8)}",
                                name = name,
                                daagNumber = daag,
                                description = description,
                                geometryType = KmlGeometryType.POLYLINE,
                                points = pts,
                                colorHex = colorHex,
                            )
                        )
                    }
                }
                pointEl != null -> {
                    val coordsText = findDescendantByLocalName(pointEl, "coordinates")?.textContent.orEmpty()
                    val pts = parseCoordinatesList(coordsText, dropClosingDuplicate = false)
                    if (pts.isNotEmpty()) {
                        placemarks.add(
                            KmlPlacemarkOverlay(
                                id = "kml_pm_${UUID.randomUUID().toString().take(8)}",
                                name = name,
                                daagNumber = daag,
                                description = description,
                                geometryType = KmlGeometryType.POINT,
                                points = listOf(pts.first()),
                                colorHex = colorHex,
                            )
                        )
                    }
                }
            }
        }

        return ParsedKmlDocument(
            groundOverlays = groundOverlays,
            placemarks = placemarks,
        )
    }

    /**
     * Converts a [ParsedKmlGroundOverlay] + resolved local image path into a [MapGroundOverlayModel].
     */
    fun toGroundOverlayModel(
        parsed: ParsedKmlGroundOverlay,
        resolvedImagePath: String,
        widthPx: Int,
        heightPx: Int,
        sourceType: MapOverlaySourceType,
    ): MapGroundOverlayModel {
        val (center, spans, rotation) = GeoOverlayMath.fromLatLonBox(
            north = parsed.north,
            south = parsed.south,
            east = parsed.east,
            west = parsed.west,
            kmlRotationDeg = parsed.kmlRotationDeg,
        )
        return MapGroundOverlayModel(
            id = "ov_${UUID.randomUUID().toString().take(8)}",
            name = parsed.name,
            imagePath = resolvedImagePath,
            centerLat = center.latitude,
            centerLng = center.longitude,
            latSpanDeg = spans.first,
            lngSpanDeg = spans.second,
            rotationDeg = rotation,
            opacity = parsed.opacity.coerceIn(0.05f, 1f),
            isLocked = false,
            isVisible = true,
            aspectLocked = true,
            imageWidthPx = widthPx.coerceAtLeast(1),
            imageHeightPx = heightPx.coerceAtLeast(1),
            sourceType = sourceType,
        )
    }

    /**
     * Generates a Google Earth-compatible KML document containing the active [overlay]
     * and any measured [layers] (with Daag numbers and areas).
     */
    fun buildKmlXml(
        overlay: MapGroundOverlayModel?,
        imageHref: String?,
        layers: List<PolygonLayer>,
    ): String {
        val sb = StringBuilder()
        sb.appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
        sb.appendLine("""<kml xmlns="http://www.opengis.net/kml/2.2">""")
        sb.appendLine("  <Document>")
        sb.appendLine("    <name>${escapeXml(overlay?.name ?: "Easy Area Export")}</name>")

        if (overlay != null && !imageHref.isNullOrBlank()) {
            val box = GeoOverlayMath.toLatLonBox(overlay)
            val alphaHex = String.format(
                Locale.US,
                "%02x",
                (overlay.opacity.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255),
            )
            sb.appendLine("    <GroundOverlay>")
            sb.appendLine("      <name>${escapeXml(overlay.name)}</name>")
            sb.appendLine("      <color>${alphaHex}ffffff</color>")
            sb.appendLine("      <Icon>")
            sb.appendLine("        <href>${escapeXml(imageHref)}</href>")
            sb.appendLine("      </Icon>")
            sb.appendLine("      <LatLonBox>")
            sb.appendLine("        <north>${String.format(Locale.US, "%.8f", box.north)}</north>")
            sb.appendLine("        <south>${String.format(Locale.US, "%.8f", box.south)}</south>")
            sb.appendLine("        <east>${String.format(Locale.US, "%.8f", box.east)}</east>")
            sb.appendLine("        <west>${String.format(Locale.US, "%.8f", box.west)}</west>")
            sb.appendLine("        <rotation>${String.format(Locale.US, "%.4f", box.kmlRotationDeg)}</rotation>")
            sb.appendLine("      </LatLonBox>")
            sb.appendLine("    </GroundOverlay>")
        }

        val shotokUnit = UnitRegistry.findAreaUnit("shotok", emptyList())
        layers.filter { it.points.size >= 3 }.forEach { layer ->
            val label = layer.displayLabel()
            val shotok = UnitRegistry.convertAreaFromSqMeters(layer.areaSqMeters, shotokUnit)
            val sqFt = layer.areaSqMeters / UnitRegistry.SQ_METERS_PER_SQ_FOOT
            val desc = String.format(
                Locale.US,
                "Daag: %s | Area: %.2f Shotok (%.1f sq ft)",
                layer.daagNumber.ifBlank { "-" },
                shotok,
                sqFt,
            )
            val kmlPolyColor = hexToKmlColor(layer.colorHex, alphaHex = "55")
            val kmlLineColor = hexToKmlColor(layer.colorHex, alphaHex = "ff")
            val closedPts = layer.points + layer.points.first()
            val coordsStr = closedPts.joinToString(" ") { pt ->
                String.format(Locale.US, "%.8f,%.8f,0", pt.b, pt.a)
            }
            sb.appendLine("    <Placemark>")
            sb.appendLine("      <name>${escapeXml(label)}</name>")
            sb.appendLine("      <description>${escapeXml(desc)}</description>")
            sb.appendLine("      <Style>")
            sb.appendLine("        <LineStyle><color>$kmlLineColor</color><width>3</width></LineStyle>")
            sb.appendLine("        <PolyStyle><color>$kmlPolyColor</color></PolyStyle>")
            sb.appendLine("      </Style>")
            sb.appendLine("      <Polygon>")
            sb.appendLine("        <outerBoundaryIs><LinearRing><coordinates>$coordsStr</coordinates></LinearRing></outerBoundaryIs>")
            sb.appendLine("      </Polygon>")
            sb.appendLine("    </Placemark>")
        }

        sb.appendLine("  </Document>")
        sb.appendLine("</kml>")
        return sb.toString()
    }

    /**
     * Packages [overlay] (with [imageBytes] stored at `files/<imageFileName>`) and optional [layers]
     * into a valid KMZ archive readable by Google Earth.
     */
    fun buildKmzArchive(
        overlay: MapGroundOverlayModel?,
        imageBytes: ByteArray?,
        imageFileName: String,
        layers: List<PolygonLayer>,
    ): ByteArray {
        val safeImageName = imageFileName.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "overlay.jpg" }
        val href = if (overlay != null && imageBytes != null) "files/$safeImageName" else null
        val kmlXml = buildKmlXml(overlay, href, layers)

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            zos.putNextEntry(ZipEntry("doc.kml"))
            zos.write(kmlXml.toByteArray(StandardCharsets.UTF_8))
            zos.closeEntry()

            if (href != null && imageBytes != null) {
                zos.putNextEntry(ZipEntry(href))
                zos.write(imageBytes)
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }

    /** Parses KML `<coordinates>` string (`lng,lat[,alt] ...`) into `MeasurementPoint(lat, lng)`. */
    fun parseCoordinatesList(raw: String, dropClosingDuplicate: Boolean): List<MeasurementPoint> {
        val tokens = raw.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        val pts = tokens.mapNotNull { token ->
            val parts = token.split(',')
            if (parts.size < 2) return@mapNotNull null
            val lng = parts[0].toDoubleOrNull() ?: return@mapNotNull null
            val lat = parts[1].toDoubleOrNull() ?: return@mapNotNull null
            if (lat !in -90.0..90.0 || lng !in -180.0..180.0) return@mapNotNull null
            MeasurementPoint(a = lat, b = lng)
        }
        return if (dropClosingDuplicate && pts.size >= 4 && pts.first() == pts.last()) {
            pts.dropLast(1)
        } else {
            pts
        }
    }

    /** Converts KML `AABBGGRR` color into `#RRGGBB` and normalized opacity `0f..1f`. */
    fun parseKmlColor(raw: String, defaultHex: String, defaultAlpha: Float): Pair<String, Float> {
        val clean = raw.trim().removePrefix("#")
        if (clean.length != 8) return defaultHex to defaultAlpha
        val aa = clean.substring(0, 2).toIntOrNull(16) ?: return defaultHex to defaultAlpha
        val bb = clean.substring(2, 4)
        val gg = clean.substring(4, 6)
        val rr = clean.substring(6, 8)
        val validRgb = "$rr$gg$bb".all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
        if (!validRgb) return defaultHex to defaultAlpha
        return "#${rr}${gg}${bb}".uppercase(Locale.US) to (aa / 255f).coerceIn(0f, 1f)
    }

    private fun hexToKmlColor(hex: String, alphaHex: String): String {
        val clean = hex.trim().removePrefix("#")
        if (clean.length != 6) return "${alphaHex}E5464F"
        val rr = clean.substring(0, 2)
        val gg = clean.substring(2, 4)
        val bb = clean.substring(4, 6)
        return "${alphaHex}${bb}${gg}${rr}".lowercase(Locale.US)
    }

    private fun extractPlacemarkColorHex(placemark: Element): String? {
        val lineStyle = findDescendantByLocalName(placemark, "LineStyle")
        val polyStyle = findDescendantByLocalName(placemark, "PolyStyle")
        val raw = lineStyle?.let { childText(it, "color") }
            ?: polyStyle?.let { childText(it, "color") }
            ?: return null
        return parseKmlColor(raw, "#0EA5E9", 1f).first
    }

    private fun firstChildByLocalName(parent: Element, localName: String): Element? {
        val children = parent.childNodes
        for (i in 0 until children.length) {
            val node = children.item(i)
            if (node.nodeType == Node.ELEMENT_NODE) {
                val el = node as Element
                val name = el.localName ?: el.tagName
                if (name.equals(localName, ignoreCase = true)) return el
            }
        }
        return null
    }

    private fun findDescendantByLocalName(parent: Element, localName: String): Element? {
        val nodes = parent.getElementsByTagNameNS("*", localName)
        if (nodes.length > 0) return nodes.item(0) as? Element
        val fallback = parent.getElementsByTagName(localName)
        return if (fallback.length > 0) fallback.item(0) as? Element else null
    }

    private fun childText(parent: Element, localName: String): String? =
        firstChildByLocalName(parent, localName)?.textContent

    private fun escapeXml(input: String): String =
        input.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
}
