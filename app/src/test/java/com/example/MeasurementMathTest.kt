package com.example

import com.example.data.MapGroundOverlayModel
import com.example.data.MeasurementPoint
import com.example.data.PolygonLayer
import com.example.domain.GeoMath
import com.example.domain.GeoOverlayMath
import com.example.domain.GeoPoint
import com.example.domain.KmlKmzCodec
import com.example.domain.PlanarMath
import com.example.domain.PlanarPoint
import com.example.domain.UnitRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

class MeasurementMathTest {
    @Test
    fun unitConversions_matchExactInternationalFootFactors() {
        val shotok = UnitRegistry.findAreaUnit("shotok", emptyList())
        val sqft = UnitRegistry.findAreaUnit("sqft", emptyList())
        val katha = UnitRegistry.findAreaUnit("katha", emptyList())
        val acre = UnitRegistry.findAreaUnit("acre", emptyList())

        // 1 Shotok = 435.6 sq ft; 100 Shotok = 1 Acre; 1 Katha = 720 sq ft
        assertEquals(435.6, UnitRegistry.convertArea(1.0, shotok, sqft), 1e-6)
        assertEquals(100.0, UnitRegistry.convertArea(1.0, acre, shotok), 1e-6)
        assertEquals(720.0, UnitRegistry.convertArea(1.0, katha, sqft), 1e-6)
    }

    @Test
    fun planarShoelace_computesCalibratedPlotAreaAndPerimeter() {
        // 1 Chain = 66 ft, scaled at 10 px/ft -> 660 px square
        val pxPerFt = 10.0
        val points = listOf(
            PlanarPoint(0.0, 0.0),
            PlanarPoint(660.0, 0.0),
            PlanarPoint(660.0, 660.0),
            PlanarPoint(0.0, 660.0),
        )
        val areaSqM = PlanarMath.planarPolygonAreaSqMeters(points, pxPerFt)
        val perimM = PlanarMath.planarPerimeterMeters(points, pxPerFt)

        // 66 ft * 66 ft = 4356 sq ft = 10 Shotok
        val shotok = UnitRegistry.findAreaUnit("shotok", emptyList())
        val areaShotok = UnitRegistry.convertAreaFromSqMeters(areaSqM, shotok)
        assertEquals(10.0, areaShotok, 1e-6)
        assertEquals(264.0, perimM / UnitRegistry.METERS_PER_FOOT, 1e-6)
    }

    @Test
    fun irregularPolygon_triangulatesAndValidatesTriangleInequality() {
        // 30x40 rectangle split by 50 diagonal
        val valid = PlanarMath.computeIrregularPolygon(
            sidesFeet = listOf(30.0, 40.0, 30.0, 40.0),
            diagonalsFeet = listOf(50.0),
        )
        assertNull(valid.errorMessage)
        assertEquals(1200.0, valid.areaSqFeet, 1e-6)
        assertEquals(140.0, valid.perimeterFeet, 1e-6)

        val invalid = PlanarMath.computeIrregularPolygon(
            sidesFeet = listOf(10.0, 10.0, 10.0, 10.0),
            diagonalsFeet = listOf(50.0), // 10 + 10 < 50
        )
        assertNotNull(invalid.errorMessage)
    }

    @Test
    fun sphericalAreaAndHaversine_returnReasonablePositiveValues() {
        val square = listOf(
            GeoPoint(23.8100, 90.4100),
            GeoPoint(23.8100, 90.4110),
            GeoPoint(23.8110, 90.4110),
            GeoPoint(23.8110, 90.4100),
        )
        val area = GeoMath.sphericalPolygonAreaSqMeters(square)
        val perim = GeoMath.polygonPerimeterMeters(square)
        assertTrue(area in 10000.0..13000.0)
        assertTrue(perim in 400.0..460.0)
    }

    @Test
    fun overlayCornersAndLatLonBox_roundTripWithRotation() {
        val overlay = MapGroundOverlayModel(
            id = "ov_1",
            name = "Joyra Mouza",
            imagePath = "/tmp/joyra.jpg",
            centerLat = 23.8103,
            centerLng = 90.4125,
            latSpanDeg = 0.004,
            lngSpanDeg = 0.005,
            rotationDeg = 25f,
            opacity = 0.7f,
        )
        val corners = GeoOverlayMath.computeCorners(overlay)
        assertTrue(corners.topLeft.latitude > overlay.centerLat)
        assertTrue(corners.bottomRight.latitude < overlay.centerLat)

        val box = GeoOverlayMath.toLatLonBox(overlay)
        assertEquals(-25.0, box.kmlRotationDeg, 1e-4)

        val (center, spans, rot) = GeoOverlayMath.fromLatLonBox(
            north = box.north,
            south = box.south,
            east = box.east,
            west = box.west,
            kmlRotationDeg = box.kmlRotationDeg,
        )
        assertEquals(overlay.centerLat, center.latitude, 1e-6)
        assertEquals(overlay.centerLng, center.longitude, 1e-6)
        assertEquals(overlay.latSpanDeg, spans.first, 1e-6)
        assertEquals(overlay.lngSpanDeg, spans.second, 1e-6)
        assertEquals(overlay.rotationDeg, rot, 1e-3f)
    }

    @Test
    fun kmlKmzCodec_buildsValidKmzAndParsesOverlayAndDaagPlacemarks() {
        val overlay = MapGroundOverlayModel(
            id = "ov_kmz",
            name = "Joyra Sheet 1",
            imagePath = "joyra.jpg",
            centerLat = 23.8103,
            centerLng = 90.4125,
            latSpanDeg = 0.003,
            lngSpanDeg = 0.004,
            rotationDeg = -15f,
            opacity = 0.8f,
        )
        val layer = PolygonLayer(
            id = "layer_1",
            name = "North Plot",
            colorHex = "#4F46E5",
            areaSqMeters = 404.6856,
            perimeterMeters = 80.0,
            points = listOf(
                MeasurementPoint(23.810, 90.412),
                MeasurementPoint(23.810, 90.413),
                MeasurementPoint(23.811, 90.413),
                MeasurementPoint(23.811, 90.412),
            ),
            daagNumber = "412",
        )
        assertEquals("Daag 412 • North Plot", layer.displayLabel())
        assertEquals("Daag 412", layer.shortBadgeLabel())

        val kmzBytes = KmlKmzCodec.buildKmzArchive(
            overlay = overlay,
            imageBytes = byteArrayOf(1, 2, 3, 4),
            imageFileName = "joyra.jpg",
            layers = listOf(layer),
        )

        var kmlBytes: ByteArray? = null
        var hasImageEntry = false
        ZipInputStream(ByteArrayInputStream(kmzBytes)).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                if (entry.name == "doc.kml") {
                    kmlBytes = zis.readBytes()
                } else if (entry.name == "files/joyra.jpg") {
                    hasImageEntry = true
                }
                zis.closeEntry()
            }
        }
        assertTrue(hasImageEntry)
        assertNotNull(kmlBytes)

        val parsed = KmlKmzCodec.parseKml(kmlBytes!!)
        assertEquals(1, parsed.groundOverlays.size)
        assertEquals("Joyra Sheet 1", parsed.groundOverlays[0].name)
        assertEquals("files/joyra.jpg", parsed.groundOverlays[0].href)
        assertEquals(15.0, parsed.groundOverlays[0].kmlRotationDeg, 1e-3)
        assertEquals(0.8f, parsed.groundOverlays[0].opacity, 0.02f)

        assertEquals(1, parsed.placemarks.size)
        assertEquals("412", parsed.placemarks[0].daagNumber)
        assertEquals(4, parsed.placemarks[0].points.size)
    }
}
