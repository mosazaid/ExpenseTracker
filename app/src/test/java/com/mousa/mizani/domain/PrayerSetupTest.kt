package com.mousa.mizani.domain

import com.mousa.mizani.core.location.DeviceLocationInfo
import com.mousa.mizani.domain.prayer.CityLocation
import com.mousa.mizani.domain.prayer.PrayerCalculationMethod
import com.mousa.mizani.domain.prayer.PrayerSetup
import com.mousa.mizani.domain.prayer.PrayerTimesCalculator
import com.mousa.mizani.domain.prayer.SavedPrayerLocation
import com.mousa.mizani.domain.prayer.nextPrayerTime
import com.mousa.mizani.domain.prayer.resolvePrayerSetup
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class PrayerSetupTest {

    private val originalZone = TimeZone.getDefault()
    private val amman = PrayerTimesCalculator.PRESET_CITIES.first { it.nameEn == "Amman, Jordan" }
    private val ammanSetup = PrayerSetup(amman, PrayerCalculationMethod.JORDAN)

    @Before
    fun useAmmanTime() = TimeZone.setDefault(TimeZone.getTimeZone("Asia/Amman"))

    @After
    fun restoreZone() = TimeZone.setDefault(originalZone)

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        Calendar.getInstance().apply { clear(); set(year, month - 1, day, hour, minute) }.timeInMillis

    private fun isha(method: PrayerCalculationMethod, millis: Long): String =
        PrayerTimesCalculator.calculateDaySchedule(amman, java.util.Date(millis), method, true).isha24

    private fun detected(latitude: Double, longitude: Double, country: String?) = DeviceLocationInfo(
        latitude = latitude, longitude = longitude, countryCode = country, cityName = "Here",
        detectedCurrencyCode = "JOD", nearestPresetCity = amman, elevationMeters = 800.0
    )

    @Test
    fun `Jordan method gives the Isha time the user expects`() {
        assertEquals("18:58", isha(PrayerCalculationMethod.JORDAN, at(2026, 11, 30, 12, 0)))
    }

    @Test
    fun `a 90 minute method gives an Isha about ten minutes later`() {
        assertEquals("19:08", isha(PrayerCalculationMethod.UMM_AL_QURA, at(2026, 11, 30, 12, 0)))
        assertEquals("19:08", isha(PrayerCalculationMethod.QATAR, at(2026, 11, 30, 12, 0)))
    }

    @Test
    fun `with no location at all it uses Amman with the Jordan method`() {
        val setup = resolvePrayerSetup(detected = null, saved = null, savedMethodKey = null, deviceUtcOffsetHours = 3.0)

        assertEquals(ammanSetup.city, setup.city)
        assertEquals(PrayerCalculationMethod.JORDAN, setup.method)
    }

    @Test
    fun `without a current location it keeps the last saved one`() {
        val mecca = CityLocation("Mecca", "مكة", 21.42, 39.83, 3.0, 277.0)

        val setup = resolvePrayerSetup(null, SavedPrayerLocation(mecca, "SA"), null, 3.0)

        assertEquals(mecca, setup.city)
        assertEquals(PrayerCalculationMethod.UMM_AL_QURA, setup.method)
    }

    @Test
    fun `a current location is used at its exact coordinates`() {
        val setup = resolvePrayerSetup(detected(32.5, 35.8, "JO"), null, null, 3.0)

        assertEquals(32.5, setup.city.latitude, 0.0)
        assertEquals(35.8, setup.city.longitude, 0.0)
        assertEquals(800.0, setup.city.elevationMeters, 0.0)
        assertEquals("JO", setup.countryCode)
    }

    @Test
    fun `a method the user chose wins over the country`() {
        val setup = resolvePrayerSetup(detected(31.9, 35.9, "JO"), null, "EGYPT", 3.0)

        assertEquals(PrayerCalculationMethod.EGYPT, setup.method)
    }

    @Test
    fun `an unknown saved method falls back to the country`() {
        val setup = resolvePrayerSetup(detected(31.9, 35.9, "JO"), null, "REMOVED", 3.0)

        assertEquals(PrayerCalculationMethod.JORDAN, setup.method)
    }

    @Test
    fun `before today's prayer the reminder is today`() {
        val next = nextPrayerTime("Isha", ammanSetup, afterMillis = at(2026, 11, 30, 9, 0))

        assertEquals(at(2026, 11, 30, 18, 58), next?.atMillis)
        assertEquals("18:58", next?.time24)
    }

    @Test
    fun `after a reminder fires the next one uses tomorrow's own time`() {
        val fired = at(2026, 11, 1, 19, 9)

        val next = nextPrayerTime("Isha", ammanSetup, fired, minimumLeadMillis = SIX_HOURS)

        assertEquals(isha(PrayerCalculationMethod.JORDAN, at(2026, 11, 2, 12, 0)), next?.time24)
        assertTrue(next!!.atMillis > at(2026, 11, 2, 0, 0))
    }

    @Test
    fun `a later time tomorrow never fires twice on the same day`() {
        // In March Isha gets later each day, so tomorrow's clock time is still ahead today.
        val todayIsha = isha(PrayerCalculationMethod.JORDAN, at(2027, 3, 10, 12, 0)).split(":")
        val fired = at(2027, 3, 10, todayIsha[0].toInt(), todayIsha[1].toInt())

        val next = nextPrayerTime("Isha", ammanSetup, fired, minimumLeadMillis = SIX_HOURS)

        assertTrue(next!!.atMillis > at(2027, 3, 11, 0, 0))
    }

    @Test
    fun `an unknown prayer name schedules nothing`() {
        assertEquals(null, nextPrayerTime("Sunrise?", ammanSetup, at(2026, 11, 30, 9, 0)))
    }

    private companion object {
        const val SIX_HOURS = 6 * 60 * 60 * 1000L
    }
}
