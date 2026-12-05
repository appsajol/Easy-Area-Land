package com.example.domain

import java.util.Locale
import kotlin.math.abs

data class AreaUnit(
    val id: String,
    val name: String,
    val symbol: String,
    val sqMetersFactor: Double,
    val isCustom: Boolean = false,
)

data class DistanceUnit(
    val id: String,
    val name: String,
    val symbol: String,
    val metersFactor: Double,
    val isAreaSqFtOption: Boolean = false,
)

object UnitRegistry {
    const val SQ_METERS_PER_SQ_FOOT = 0.09290304
    const val METERS_PER_FOOT = 0.3048

    val DEFAULT_AREA_UNITS: List<AreaUnit> = listOf(
        AreaUnit("shotok", "Shotok", "shotok", 40.468564224),
        AreaUnit("sqft", "Sq Foot", "ft²", 0.09290304),
        AreaUnit("sqm", "Sq Meter", "m²", 1.0),
        AreaUnit("sqyd", "Sq Yard", "yd²", 0.83612736),
        AreaUnit("acre", "Acre", "ac", 4046.8564224),
        AreaUnit("hectare", "Hectare", "ha", 10000.0),
        AreaUnit("katha", "Katha", "katha", 66.8901888),
        AreaUnit("bigha_bengal", "Bigha (Bengal/Assam)", "bigha", 1337.803776),
        AreaUnit("bigha_gujarat", "Bigha (Gujarat/Raj)", "bigha-gj", 1618.74256896),
        AreaUnit("bigha_pucca", "Bigha-Pucca", "bigha-p", 2529.285264),
        AreaUnit("biswa", "Biswa", "biswa", 126.4642632),
        AreaUnit("guntha", "Guntha", "guntha", 101.17141056),
    )

    val HUD_SECONDARY_UNITS: List<DistanceUnit> = listOf(
        DistanceUnit("ft", "Foot", "ft", 0.3048),
        DistanceUnit("ft2", "Sq Foot", "ft²", SQ_METERS_PER_SQ_FOOT, isAreaSqFtOption = true),
        DistanceUnit("m", "Meter", "m", 1.0),
        DistanceUnit("yd", "Yard", "yd", 0.9144),
        DistanceUnit("km", "Kilometer", "km", 1000.0),
        DistanceUnit("mi", "Mile", "mi", 1609.344),
    )

    val DISTANCE_UNITS: List<DistanceUnit> = HUD_SECONDARY_UNITS.filter { !it.isAreaSqFtOption }

    fun allAreaUnits(customUnits: List<AreaUnit>): List<AreaUnit> =
        DEFAULT_AREA_UNITS + customUnits

    fun findAreaUnit(id: String, customUnits: List<AreaUnit>): AreaUnit =
        allAreaUnits(customUnits).firstOrNull { it.id == id } ?: DEFAULT_AREA_UNITS.first()

    fun convertAreaFromSqMeters(sqMeters: Double, targetUnit: AreaUnit): Double {
        if (targetUnit.sqMetersFactor <= 0.0) return 0.0
        return sqMeters / targetUnit.sqMetersFactor
    }

    fun convertArea(value: Double, fromUnit: AreaUnit, toUnit: AreaUnit): Double {
        if (toUnit.sqMetersFactor <= 0.0) return 0.0
        return (value * fromUnit.sqMetersFactor) / toUnit.sqMetersFactor
    }

    fun convertSqFeetFromUnitArea(areaInUnit: Double, unit: AreaUnit): Double =
        (areaInUnit * unit.sqMetersFactor) / SQ_METERS_PER_SQ_FOOT

    fun convertDistanceFromMeters(meters: Double, targetUnit: DistanceUnit): Double {
        if (targetUnit.metersFactor <= 0.0) return 0.0
        return meters / targetUnit.metersFactor
    }

    fun formatValue(value: Double, decimals: Int = 2): String {
        if (value.isNaN() || value.isInfinite()) return "0.00"
        val absVal = abs(value)
        val effectiveDecimals = when {
            absVal == 0.0 -> decimals
            absVal < 0.01 -> 4
            absVal < 1.0 -> 3
            else -> decimals
        }
        return String.format(Locale.US, "%.${effectiveDecimals}f", value)
    }

    fun formatCompact(value: Double): String {
        if (value.isNaN() || value.isInfinite()) return "0"
        val absVal = abs(value)
        return when {
            absVal == 0.0 -> "0.00"
            absVal < 0.001 -> String.format(Locale.US, "%.5f", value)
            absVal < 0.1 -> String.format(Locale.US, "%.4f", value)
            absVal < 100.0 -> String.format(Locale.US, "%.2f", value)
            else -> String.format(Locale.US, "%,.2f", value)
        }
    }
}
