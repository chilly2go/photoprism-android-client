package ua.com.radiokot.photoprism

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.module.kotlin.registerKotlinModule
import org.junit.Assert
import org.junit.Test
import ua.com.radiokot.photoprism.features.photoedit.data.model.PhotoDateTime
import ua.com.radiokot.photoprism.features.photoedit.data.model.PhotoEditForm
import ua.com.radiokot.photoprism.features.photoedit.data.model.PhotoInfo
import ua.com.radiokot.photoprism.features.photoedit.logic.PhotoEditBuilder
import ua.com.radiokot.photoprism.features.photoedit.logic.PhotoCoordinates

class PhotoEditBuilderTest {
    private val original = PhotoInfo(
        uid = "p1",
        id = 42,
        title = "Wood / Walsrode / 2026",
        caption = "",
        dateTime = PhotoDateTime(2026, 5, 1, 14, 30, 5),
        isDateUncertain = false,
        timeZone = "Europe/Berlin",
        takenSrc = "meta",
        location = PhotoInfo.Location(52.8, 9.6),
        placeLabel = "Walsrode",
        camera = null,
        lens = null,
        exposure = null,
        file = null,
        originalName = null,
        keywords = "wood, walsrode",
        notes = "",
        artist = "",
        copyright = "",
        labels = emptyList(),
        people = emptyList(),
        details = PhotoInfo.Details(
            keywords = "wood, walsrode",
            subject = "Wald",
            subjectSrc = "meta",
            license = "CC",
            licenseSrc = "xmp",
        ),
    )
    private val form = PhotoEditForm.fromInfo(original)
    private val mapper = ObjectMapper().registerKotlinModule()

    @Test
    fun nothingChanged() {
        Assert.assertNull(PhotoEditBuilder.build(original, form))
        // Whitespace only doesn't count.
        Assert.assertNull(PhotoEditBuilder.build(original, form.copy(title = original.title + " ")))
    }

    @Test
    fun titleOnly() {
        val edit = PhotoEditBuilder.build(original, form.copy(title = " Spaziergang "))!!
        Assert.assertEquals(
            """{"Title":"Spaziergang","TitleSrc":"manual"}""",
            mapper.writeValueAsString(edit)
        )
    }

    @Test
    fun dateInSummerTime() {
        val edit = PhotoEditBuilder.build(
            original,
            form.copy(dateTime = PhotoDateTime(2020, 10, 6, 22, 3, 26))
        )!!
        Assert.assertEquals("2020-10-06T22:03:26Z", edit.takenAtLocal)
        Assert.assertEquals("2020-10-06T20:03:26Z", edit.takenAt)
        Assert.assertEquals("Europe/Berlin", edit.timeZone)
        Assert.assertEquals("manual", edit.takenSrc)
        Assert.assertEquals(2020, edit.year)
        Assert.assertEquals(10, edit.month)
        Assert.assertEquals(6, edit.day)
        Assert.assertNull(edit.title)
        Assert.assertNull(edit.lat)
        Assert.assertNull(edit.details)
    }

    @Test
    fun zoneOnlyKeepsWallTime() {
        val edit = PhotoEditBuilder.build(original, form.copy(timeZone = "UTC"))!!
        Assert.assertEquals("2026-05-01T14:30:05Z", edit.takenAtLocal)
        Assert.assertEquals("2026-05-01T14:30:05Z", edit.takenAt)
        Assert.assertEquals("UTC", edit.timeZone)
    }

    @Test
    fun localZoneSendsWallTime() {
        val edit = PhotoEditBuilder.build(original, form.copy(timeZone = "Local"))!!
        Assert.assertEquals("2026-05-01T14:30:05Z", edit.takenAt)
        Assert.assertEquals("Local", edit.timeZone)
    }

    @Test
    fun locationSetAndRemoved() {
        val set = PhotoEditBuilder.build(original, form.copy(location = PhotoInfo.Location(52.3759, 9.732)))!!
        Assert.assertEquals(52.3759, set.lat!!, 0.0)
        Assert.assertEquals(9.732, set.lng!!, 0.0)
        Assert.assertEquals("manual", set.placeSrc)
        Assert.assertNull(set.country)

        val removed = PhotoEditBuilder.build(original, form.copy(location = null))!!
        Assert.assertEquals(0.0, removed.lat!!, 0.0)
        Assert.assertEquals(0.0, removed.lng!!, 0.0)
        Assert.assertEquals("zz", removed.country)
        Assert.assertEquals("manual", removed.placeSrc)

        // The text field rounds to 6 digits.
        Assert.assertNull(
            PhotoEditBuilder.build(original, form.copy(location = PhotoInfo.Location(52.8000001, 9.6)))
        )
    }

    @Test
    fun detailsNeedPhotoId() {
        val edit = PhotoEditBuilder.build(original, form.copy(notes = "Mit Oma"))!!
        Assert.assertEquals(
            """{"Details":{"PhotoID":42,"Keywords":"wood, walsrode","KeywordsSrc":"",""" +
                    """"Notes":"Mit Oma","NotesSrc":"manual","Subject":"Wald","SubjectSrc":"meta",""" +
                    """"Artist":"","ArtistSrc":"","Copyright":"","CopyrightSrc":"",""" +
                    """"License":"CC","LicenseSrc":"xmp"}}""",
            mapper.writeValueAsString(edit)
        )
        Assert.assertNull(
            PhotoEditBuilder.build(original.copy(id = null), form.copy(notes = "Mit Oma"))
        )
    }

    @Test
    fun parseDateTime() {
        Assert.assertEquals(
            PhotoDateTime(2020, 10, 6, 22, 3, 26),
            PhotoDateTime.parse("2020-10-06T22:03:26.123456Z")
        )
        Assert.assertNull(PhotoDateTime.parse("0001-01"))
    }

    @Test
    fun coordinates() {
        Assert.assertEquals(
            PhotoInfo.Location(52.3759, 9.732),
            PhotoCoordinates.parse(" 52.3759, 9.732 ")
        )
        Assert.assertEquals(
            PhotoInfo.Location(-33.8, 151.2),
            PhotoCoordinates.parse("-33.8 151.2")
        )
        Assert.assertNull(PhotoCoordinates.parse("91, 10"))
        Assert.assertNull(PhotoCoordinates.parse("52,37 9,73"))
        Assert.assertEquals(
            "52.375900, 9.732000",
            PhotoCoordinates.format(PhotoInfo.Location(52.3759, 9.732))
        )
    }
}
