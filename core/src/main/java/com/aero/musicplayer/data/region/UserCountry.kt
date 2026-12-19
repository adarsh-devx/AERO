package com.aero.musicplayer.data

import android.content.Context
import android.telephony.TelephonyManager
import java.util.Locale

/**
 * Which country the listener is in, for suggestions that start from its
 * charts: where the phone is, when approximate location is allowed; else its
 * mobile network or SIM; else the region of its language. The language comes
 * last because many phones run in English (US) far from the US.
 */
object UserCountry {

    /** A country, and the state or province within it when the phone's position names one. */
    data class Where(val country: String?, val state: String?)

    /** Two-letter country code, upper case, or null when nothing names one. */
    suspend fun detect(context: Context): String? = locate(context).country

    /** The country as [detect] finds it, with the state when it came from the phone's position. */
    suspend fun locate(context: Context): Where {
        val country = pick(network(context), Locale.getDefault().country)
        return Where(country, null)
    }

    /** The country without asking for the phone's position: its mobile network or SIM, else its language's region. */
    fun quick(context: Context): String? = pick(network(context), Locale.getDefault().country)

    /** The first of these that is a country code. */
    internal fun pick(vararg candidates: String?): String? =
        candidates.firstNotNullOfOrNull { it?.trim()?.uppercase(Locale.ROOT)?.takeIf { c -> c.length == 2 && c.all(Char::isLetter) } }

    private fun network(context: Context): String? = runCatching {
        val phone = context.getSystemService(TelephonyManager::class.java) ?: return null
        phone.networkCountryIso?.takeIf { it.length == 2 } ?: phone.simCountryIso?.takeIf { it.length == 2 }
    }.getOrNull()
}

