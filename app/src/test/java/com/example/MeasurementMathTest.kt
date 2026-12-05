package com.example

import com.example.domain.GeoMath
import com.example.domain.GeoPoint
import com.example.domain.PlanarMath
import com.example.domain.PlanarPoint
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
}
