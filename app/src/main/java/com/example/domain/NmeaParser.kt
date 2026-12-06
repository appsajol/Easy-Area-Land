package com.example.domain

/**
 * Pure Kotlin NMEA-0183 parser for external Bluetooth RTK-GNSS & GPS receivers
 * supporting $GPGGA / $GNGGA and $GPRMC / $GNRMC sentences.
 */
data class NmeaFix(
    val latitude: Double,
    val longitude: Double,
    val fixQuality: Int,
    val fixQualityLabel: String,
    val satellites: Int,
    val hdop: Float?,
    val altitudeMeters: Double?,
)

object NmeaParser {

    fun parseSentence(rawLine: String): NmeaFix? {
        val line = rawLine.trim()
        if (!line.startsWith("$")) return null
        if (!verifyChecksumIfPresent(line)) return null

        val body = line.substringBefore("*")
        val parts = body.split(",")
        if (parts.isEmpty()) return null
        val type = parts[0].uppercase()

        return when {
            type.endsWith("GGA") -> parseGga(parts)
            type.endsWith("RMC") -> parseRmc(parts)
            else -> null
        }
    }

    private fun parseGga(parts: List<String>): NmeaFix? {
        if (parts.size < 10) return null
        val quality = parts[6].toIntOrNull() ?: 0
        if (quality <= 0) return null
        val lat = parseCoordinate(parts[2], parts[3]) ?: return null
        val lng = parseCoordinate(parts[4], parts[5]) ?: return null
        val sats = parts[7].toIntOrNull() ?: 0
        val hdop = parts[8].toFloatOrNull()
        val alt = parts[9].toDoubleOrNull()
        val qualityLabel = when (quality) {
            1 -> "GPS Fix"
            2 -> "DGPS Fix"
            4 -> "RTK Fixed"
            5 -> "RTK Float"
            else -> "GNSS ($quality)"
        }
        return NmeaFix(
            latitude = lat,
            longitude = lng,
            fixQuality = quality,
            fixQualityLabel = qualityLabel,
            satellites = sats,
            hdop = hdop,
            altitudeMeters = alt,
        )
    }

    private fun parseRmc(parts: List<String>): NmeaFix? {
        if (parts.size < 7) return null
        if (!parts[2].equals("A", ignoreCase = true)) return null
        val lat = parseCoordinate(parts[3], parts[4]) ?: return null
        val lng = parseCoordinate(parts[5], parts[6]) ?: return null
        return NmeaFix(
            latitude = lat,
            longitude = lng,
            fixQuality = 1,
            fixQualityLabel = "GPS RMC",
            satellites = 0,
            hdop = null,
            altitudeMeters = null,
        )
    }

    private fun parseCoordinate(rawValue: String, hemisphere: String): Double? {
        val v = rawValue.trim()
        val dotIdx = v.indexOf('.')
        if (dotIdx < 3) return null
        val degLen = dotIdx - 2
        val degrees = v.substring(0, degLen).toDoubleOrNull() ?: return null
        val minutes = v.substring(degLen).toDoubleOrNull() ?: return null
        val decimal = degrees + (minutes / 60.0)
        return when (hemisphere.trim().uppercase()) {
            "S", "W" -> -decimal
            "N", "E" -> decimal
            else -> null
        }
    }

    private fun verifyChecksumIfPresent(line: String): Boolean {
        val starIdx = line.indexOf('*')
        if (starIdx < 0) return true
        if (starIdx + 3 > line.length) return false
        val expected = line.substring(starIdx + 1, starIdx + 3).toIntOrNull(16) ?: return false
        var xor = 0
        for (i in 1 until starIdx) {
            xor = xor xor line[i].code
        }
        return xor == expected
    }
}
