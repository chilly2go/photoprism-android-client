package ua.com.radiokot.photoprism.features.photoedit.logic

import ua.com.radiokot.photoprism.features.photoedit.data.model.PhotoInfo
import java.util.Locale

object PhotoCoordinates {
    fun format(location: PhotoInfo.Location): String =
        String.format(Locale.ROOT, "%.6f, %.6f", location.lat, location.lng)

    /**
     * Reads "lat, lng" or "lat lng", the way map apps copy it.
     */
    fun parse(text: String): PhotoInfo.Location? {
        val parts = text.trim()
            .split(Regex("[,;\\s]+"))
            .filter(String::isNotEmpty)
        if (parts.size != 2) {
            return null
        }
        val lat = parts[0].toDoubleOrNull() ?: return null
        val lng = parts[1].toDoubleOrNull() ?: return null
        if (lat !in -90.0..90.0 || lng !in -180.0..180.0 || (lat == 0.0 && lng == 0.0)) {
            return null
        }
        return PhotoInfo.Location(lat, lng)
    }
}
