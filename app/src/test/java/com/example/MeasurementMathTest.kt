package com.example

import com.example.data.GeoRefControlPoint
import com.example.data.MapGroundOverlayModel
import com.example.data.MeasurementMode
import com.example.data.MeasurementPoint
import com.example.data.PolygonLayer
import com.example.domain.GeoMath
import com.example.domain.GeoOverlayMath
import com.example.domain.GeoPoint
import com.example.domain.GeoReferencingMath
import com.example.domain.KmlKmzCodec
import com.example.domain.NmeaParser
import com.example.domain.PinAdjustMath
import com.example.domain.PlanarMath
import com.example.domain.PlanarPoint
import com.example.domain.PlotSplitter
import com.example.domain.SurveyFileCodec
import com.example.domain.UnitRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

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
    fun geoReferencing_solvesPerspectiveHomographyWithSubMeterRmse() {
        val cps = listOf(
            GeoRefControlPoint(100.0, 100.0, 23.8100, 90.4100),
            GeoRefControlPoint(900.0, 120.0, 23.8100, 90.4120),
            GeoRefControlPoint(880.0, 920.0, 23.8080, 90.4120),
            GeoRefControlPoint(90.0, 900.0, 23.8080, 90.4100),
        )
        val transform = GeoReferencingMath.solveTransform(cps).getOrThrow()
        assertTrue("RMSE should be near 0m, got ${transform.rmseMeters}", transform.rmseMeters < 0.05)

        val reconstructed = transform.pixelToGeo(PlanarPoint(900.0, 120.0))
        assertEquals(23.8100, reconstructed.latitude, 1e-5)
        assertEquals(90.4120, reconstructed.longitude, 1e-5)
    }

    @Test
    fun plotSplitter_dividesEqualAndTargetAreasAccurately() {
        val poly = listOf(
            PlanarPoint(0.0, 0.0),
            PlanarPoint(1000.0, 0.0),
            PlanarPoint(1000.0, 1000.0),
            PlanarPoint(0.0, 1000.0),
        )
        val pxPerFt = 10.0 // 100 ft x 100 ft = 10,000 sq ft
        val totalSqM = PlanarMath.planarPolygonAreaSqMeters(poly, pxPerFt)

        val equal = PlotSplitter.splitPlanarEqual(poly, partsCount = 4, angleDegrees = 35.0, pixelsPerFoot = pxPerFt)
        assertNotNull(equal)
        assertEquals(4, equal!!.parts.size)
        equal.parts.forEach { part ->
            assertEquals(totalSqM / 4.0, part.areaSqMeters, 0.05)
        }

        val cutTargetSqM = totalSqM * 0.30
        val target = PlotSplitter.splitPlanarByTargetArea(poly, cutTargetSqM, angleDegrees = 20.0, pixelsPerFoot = pxPerFt)
        assertNotNull(target)
        assertEquals(cutTargetSqM, target!!.parts[0].areaSqMeters, 0.05)
        assertEquals(totalSqM * 0.70, target.parts[1].areaSqMeters, 0.05)
    }

    @Test
    fun nmeaParser_parsesRtkGgaAndChecksum() {
        val body = "GNGGA,123519,2348.6180,N,09024.7500,E,4,14,0.6,12.4,M,0.0,M,,"
        val checksum = body.fold(0) { acc, ch -> acc xor ch.code }
            .toString(16)
            .uppercase()
            .padStart(2, '0')
        val gga = "\$$body*$checksum"
        val fix = NmeaParser.parseSentence(gga)
        assertNotNull(fix)
        assertEquals(4, fix!!.fixQuality)
        assertEquals("RTK Fixed", fix.fixQualityLabel)
        assertEquals(14, fix.satellites)
        assertEquals(23.8103, fix.latitude, 1e-4)
        assertEquals(90.4125, fix.longitude, 1e-4)

        // Standard NMEA spec example sentence with literal checksum *47
        val standardGga = "\$GPGGA,123519,4807.038,N,01131.000,E,1,08,0.9,545.4,M,46.9,M,,*47"
        val standardFix = NmeaParser.parseSentence(standardGga)
        assertNotNull(standardFix)
        assertEquals(1, standardFix!!.fixQuality)
        assertEquals(8, standardFix.satellites)

        // Bad checksum must be rejected
        val corrupted = "\$$body*00"
        assertNull(NmeaParser.parseSentence(corrupted))
    }

    @Test
    fun surveyFileCodec_exportsDxfAndRoundTripsGpxKml() {
        val layer = PolygonLayer(
            id = "p1",
            name = "Dag 402",
            colorHex = "#4F46E5",
            areaSqMeters = 1234.0,
            perimeterMeters = 140.0,
            points = listOf(
                MeasurementPoint(23.8100, 90.4100),
                MeasurementPoint(23.8100, 90.4110),
                MeasurementPoint(23.8110, 90.4110),
            ),
        )
        val dxf = SurveyFileCodec.exportDxf("Joyra Plot", MeasurementMode.MAP, listOf(layer))
        assertTrue(dxf.contains("LWPOLYLINE"))
        assertTrue(dxf.contains("EASYAREA_PLOT_1"))

        val gpx = SurveyFileCodec.exportGpx("Joyra Plot", listOf(layer))
        val fromGpx = SurveyFileCodec.importGeoLayers(gpx, "plot.gpx").getOrThrow()
        assertEquals(1, fromGpx.size)
        assertEquals(3, fromGpx.first().points.size)

        val kml = SurveyFileCodec.exportKml("Joyra Plot", listOf(layer))
        val fromKml = SurveyFileCodec.importGeoLayers(kml, "plot.kml").getOrThrow()
        assertEquals(1, fromKml.size)
        assertEquals(3, fromKml.first().points.size)
    }

    @Test
    fun geoOverlayMath_preservesAspectAndLatLonBoxConversion() {
        val overlay = MapGroundOverlayModel(
            id = "ov_1",
            name = "Joyra Sheet",
            imagePath = "/tmp/joyra.jpg",
            centerLat = 23.81,
            centerLng = 90.41,
            latSpanDeg = 0.004,
            lngSpanDeg = 0.006,
            rotationDeg = 18.5f,
            imageWidthPx = 1200,
            imageHeightPx = 800,
        )
        val corners = GeoOverlayMath.computeCorners(overlay).asList()
        assertEquals(4, corners.size)

        val box = GeoOverlayMath.toLatLonBox(overlay)
        assertEquals(-18.5, box.kmlRotationDeg, 1e-3)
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
    fun kmlKmzCodec_extractsDaagAndParsesGroundOverlayAndPlacemarks() {
        assertEquals("412", KmlKmzCodec.extractDaagNumber("Daag 412"))
        assertEquals("CS-105", KmlKmzCodec.extractDaagNumber("Plot: CS-105"))

        val overlay = MapGroundOverlayModel(
            id = "ov_2",
            name = "Mouza Sheet",
            imagePath = "/tmp/mouza.jpg",
            centerLat = 23.8103,
            centerLng = 90.4125,
            latSpanDeg = 0.003,
            lngSpanDeg = 0.004,
            rotationDeg = -12f,
        )
        val layer = PolygonLayer(
            id = "l_1",
            name = "South Field",
            daagNumber = "412",
            colorHex = "#4F46E5",
            areaSqMeters = 809.37,
            perimeterMeters = 120.0,
            points = listOf(
                MeasurementPoint(23.8100, 90.4100),
                MeasurementPoint(23.8100, 90.4105),
                MeasurementPoint(23.8105, 90.4105),
            ),
        )
        val kmlXml = KmlKmzCodec.buildKmlXml(overlay, "files/mouza.jpg", listOf(layer))
        val parsed = KmlKmzCodec.parseKml(kmlXml.toByteArray())
        assertEquals(1, parsed.groundOverlays.size)
        assertEquals("files/mouza.jpg", parsed.groundOverlays.first().href)
        assertEquals(12.0, parsed.groundOverlays.first().kmlRotationDeg, 1e-2)
        assertEquals(1, parsed.placemarks.size)
        assertEquals("412", parsed.placemarks.first().daagNumber)
        assertEquals(3, parsed.placemarks.first().points.size)
    }

    @Test
    fun pinAdjustMath_nudgesInsertsAndRemovesPointsAccurately() {
        val start = PlanarPoint(10.0, 20.0)
        val nudged = PinAdjustMath.nudgePlanarPoint(start, dx = -15.0, dy = 25.0, maxWidth = 100.0, maxHeight = 100.0)
        assertEquals(0.0, nudged.x, 1e-6)
        assertEquals(45.0, nudged.y, 1e-6)

        val mid = PinAdjustMath.planarMidpoint(PlanarPoint(0.0, 0.0), PlanarPoint(100.0, 50.0))
        assertEquals(50.0, mid.x, 1e-6)
        assertEquals(25.0, mid.y, 1e-6)

        val originGeo = GeoPoint(23.8103, 90.4125)
        val movedEast = PinAdjustMath.nudgeGeoPointByMeters(originGeo, eastMeters = 10.0, northMeters = 0.0)
        val eastDist = GeoMath.haversineDistanceMeters(originGeo, movedEast)
        assertEquals(10.0, eastDist, 0.1)
        assertTrue(movedEast.longitude > originGeo.longitude)

        val initial = listOf("p1", "p2", "p3")
        val inserted = PinAdjustMath.insertPointAt(initial, 1, "p1.5")
        assertEquals(listOf("p1", "p1.5", "p2", "p3"), inserted)
        val removed = PinAdjustMath.removePointAt(inserted, 2)
        assertEquals(listOf("p1", "p1.5", "p3"), removed)
    }
}
