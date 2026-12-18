package kg.plantdoc.data

import android.content.Context

/** User choices, kept on the phone only. */
class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var language: String
        get() = prefs.getString("language", "ky") ?: "ky"
        set(v) = prefs.edit().putString("language", v).apply()

    var region: String
        get() = prefs.getString("region", "chui") ?: "chui"
        set(v) = prefs.edit().putString("region", v).apply()

    /** Off until the user turns it on: reports are sent only with consent (FR6). */
    var shareReports: Boolean
        get() = prefs.getBoolean("share_reports", false)
        set(v) = prefs.edit().putBoolean("share_reports", v).apply()

    companion object {
        /** The same keys as server/app/regions.py. Pair = (Kyrgyz name, Russian name). */
        val REGIONS: Map<String, Pair<String, String>> = linkedMapOf(
            "chui" to ("Чүй облусу" to "Чуйская область"),
            "bishkek" to ("Бишкек шаары" to "г. Бишкек"),
            "issyk_kul" to ("Ысык-Көл облусу" to "Иссык-Кульская область"),
            "naryn" to ("Нарын облусу" to "Нарынская область"),
            "talas" to ("Талас облусу" to "Таласская область"),
            "jalal_abad" to ("Жалал-Абад облусу" to "Джалал-Абадская область"),
            "osh" to ("Ош облусу" to "Ошская область"),
            "osh_city" to ("Ош шаары" to "г. Ош"),
            "batken" to ("Баткен облусу" to "Баткенская область"),
        )
    }
}
