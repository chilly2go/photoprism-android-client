package ua.com.radiokot.photoprism.features.photoedit.data.model

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Wall clock date and time of a photo, without a time zone.
 *
 * @param month 1 to 12
 */
data class PhotoDateTime(
    val year: Int,
    val month: Int,
    val day: Int,
    val hour: Int,
    val minute: Int,
    val second: Int = 0,
) {
    /**
     * Like "2020-10-06T22:03:26Z", the way PhotoPrism writes local times.
     */
    fun toApiString(): String =
        String.format(
            Locale.ROOT,
            "%04d-%02d-%02dT%02d:%02d:%02dZ",
            year, month, day, hour, minute, second
        )

    /**
     * Milliseconds of this wall time as if it was UTC, for pickers and formatters working in UTC.
     */
    fun toUtcMillis(): Long =
        toCalendar(UTC).timeInMillis

    /**
     * @return UTC time of this wall time in the [timeZone] in PhotoPrism format,
     * or this wall time itself if the zone is unknown ("Local") or UTC.
     */
    fun toUtcApiString(timeZone: String): String {
        val zone = findTimeZone(timeZone)
            ?: return toApiString()
        val millis = toCalendar(zone).timeInMillis
        return fromUtcMillis(millis).toApiString()
    }

    private fun toCalendar(zone: TimeZone): Calendar =
        Calendar.getInstance(zone).apply {
            clear()
            set(year, month - 1, day, hour, minute, second)
        }

    companion object {
        const val ZONE_LOCAL = "Local"
        const val ZONE_UTC = "UTC"
        private val UTC: TimeZone = TimeZone.getTimeZone("UTC")

        /**
         * @param value PhotoPrism time like "2020-10-06T22:03:26Z", fractions and offsets are ignored.
         */
        fun parse(value: String?): PhotoDateTime? {
            if (value == null || value.length < 19) {
                return null
            }
            return try {
                PhotoDateTime(
                    year = value.substring(0, 4).toInt(),
                    month = value.substring(5, 7).toInt(),
                    day = value.substring(8, 10).toInt(),
                    hour = value.substring(11, 13).toInt(),
                    minute = value.substring(14, 16).toInt(),
                    second = value.substring(17, 19).toInt(),
                )
            } catch (_: NumberFormatException) {
                null
            }
        }

        fun fromUtcMillis(millis: Long): PhotoDateTime =
            Calendar.getInstance(UTC).run {
                timeInMillis = millis
                PhotoDateTime(
                    year = get(Calendar.YEAR),
                    month = get(Calendar.MONTH) + 1,
                    day = get(Calendar.DAY_OF_MONTH),
                    hour = get(Calendar.HOUR_OF_DAY),
                    minute = get(Calendar.MINUTE),
                    second = get(Calendar.SECOND),
                )
            }

        /**
         * @return the zone for an IANA name, null for "Local", UTC and unknown names.
         */
        fun findTimeZone(name: String): TimeZone? {
            if (name.isEmpty() || name == ZONE_LOCAL || name.equals(ZONE_UTC, ignoreCase = true)) {
                return null
            }
            return if (name in availableZoneNames)
                TimeZone.getTimeZone(name)
            else
                null
        }

        /**
         * Region zones like "Europe/Berlin", sorted, without the legacy and Etc ones.
         */
        val availableZoneNames: Set<String> by lazy {
            TimeZone.getAvailableIDs()
                .filter { id ->
                    '/' in id
                            && !id.startsWith("Etc/")
                            && !id.startsWith("SystemV/")
                            && id.first().isUpperCase()
                }
                .toSortedSet()
        }
    }
}
