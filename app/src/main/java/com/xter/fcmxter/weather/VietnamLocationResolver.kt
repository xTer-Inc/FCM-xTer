package com.xter.fcmxter.weather

import android.content.Context
import android.location.Geocoder
import android.location.Location
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

/**
 * Free, zero-API-key Vietnam ward/commune administrative location resolver
 * matching Vietnam's post-merger administrative names with full diacritics:
 * e.g., "Phường Dương Nỗ, Huế".
 *
 * Reverse geocoding chain:
 * 1. OpenStreetMap Nominatim (zoom=16, accept-language=vi, User-Agent: xTerFlow/1.2.33)
 * 2. BigDataCloud Free Client Reverse Geocoding (localityLanguage=vi)
 * 3. Android Geocoder (Locale("vi", "VN"))
 */
object VietnamLocationResolver {
    private const val USER_AGENT = "xTerFlow/1.2.33 (Android)"

    private val PROVINCE_NORMALIZATION = mapOf(
        "tinh thua thien hue" to "Huế",
        "thua thien hue" to "Huế",
        "thua thien - hue" to "Huế",
        "thừa thiên huế" to "Huế",
        "thừa thiên - huế" to "Huế",
        "tỉnh thừa thiên huế" to "Huế",
        "thanh pho hue" to "Huế",
        "thành phố huế" to "Huế",
        "tp. hue" to "Huế",
        "tp hue" to "Huế",
        "thanh pho ho chi minh" to "TP. Hồ Chí Minh",
        "thành phố hồ chí minh" to "TP. Hồ Chí Minh",
        "ho chi minh city" to "TP. Hồ Chí Minh",
        "ho chi minh" to "TP. Hồ Chí Minh",
        "thanh pho ha noi" to "Hà Nội",
        "thành phố hà nội" to "Hà Nội",
        "ha noi" to "Hà Nội",
        "thanh pho da nang" to "Đà Nẵng",
        "thành phố đà nẵng" to "Đà Nẵng",
        "da nang" to "Đà Nẵng",
        "thanh pho hai phong" to "Hải Phòng",
        "thành phố hải phòng" to "Hải Phòng",
        "hai phong" to "Hải Phòng",
        "thanh pho can tho" to "Cần Thơ",
        "thành phố cần thơ" to "Cần Thơ",
        "can tho" to "Cần Thơ",
        "tinh ba ria - vung tau" to "TP. Hồ Chí Minh",
        "tỉnh bà rịa - vũng tàu" to "TP. Hồ Chí Minh",
        "ba ria - vung tau" to "TP. Hồ Chí Minh",
        "tinh binh duong" to "TP. Hồ Chí Minh",
        "tỉnh bình dương" to "TP. Hồ Chí Minh",
        "binh duong" to "TP. Hồ Chí Minh"
    )

    fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Float {
        val out = FloatArray(1)
        Location.distanceBetween(lat1, lon1, lat2, lon2, out)
        return out[0]
    }

    /**
     * Resolve exact accented Vietnamese "<Phường/Xã/Thị trấn>, <Tỉnh/Thành phố>" name.
     */
    fun reverseGeocodeWardProvince(context: Context, lat: Double, lon: Double): String? {
        reverseFromNominatim(lat, lon)?.takeIf { it.isNotBlank() }?.let { return it }
        reverseFromBigDataCloud(lat, lon)?.takeIf { it.isNotBlank() }?.let { return it }
        reverseFromAndroidGeocoder(context, lat, lon)?.takeIf { it.isNotBlank() }?.let { return it }
        return null
    }

    /**
     * Search Vietnamese wards, communes, districts, and cities using OpenStreetMap Nominatim
     * (countrycodes=vn, accept-language=vi) with Open-Meteo geocoding fallback.
     */
    fun searchVietnamLocations(query: String): List<CityOption> {
        val clean = query.trim()
        if (clean.length < 2) return emptyList()
        val nominatim = searchNominatim(clean)
        if (nominatim.isNotEmpty()) return nominatim
        return searchOpenMeteoFallback(clean)
    }

    fun normalizeDisplayLocation(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return trimmed
        val parts = trimmed.split(",").map { it.trim() }.filter { it.isNotBlank() }
        return when {
            parts.size >= 2 -> formatWardAndProvince(parts.first(), parts.last())
            else -> normalizeProvince(trimmed)
        }
    }

    fun isCoarseOrUnaccented(name: String): Boolean {
        val lower = name.trim().lowercase(Locale.ROOT)
        if (lower.isBlank()) return true
        // If it lacks a comma, it has no ward/commune component yet
        if (!lower.contains(",")) return true
        if (lower.contains("thanh pho hue") || lower.contains("ho chi minh city")) return true
        return false
    }

    internal fun formatWardAndProvince(wardRaw: String?, provinceRaw: String?): String {
        val ward = wardRaw?.trim().orEmpty()
            .replace(Regex("\\s+"), " ")
        val province = normalizeProvince(provinceRaw?.trim().orEmpty())

        return when {
            ward.isNotBlank() && province.isNotBlank() -> {
                val wardLower = ward.lowercase(Locale.ROOT)
                val provLower = province.lowercase(Locale.ROOT)
                if (wardLower == provLower || wardLower.contains(provLower)) {
                    province
                } else {
                    "$ward, $province"
                }
            }
            ward.isNotBlank() -> ward
            province.isNotBlank() -> province
            else -> "Huế"
        }
    }

    internal fun normalizeProvince(raw: String): String {
        val clean = raw.trim().replace(Regex("\\s+"), " ")
        if (clean.isBlank()) return ""
        val key = clean.lowercase(Locale.ROOT)
        PROVINCE_NORMALIZATION[key]?.let { return it }
        return clean
            .removePrefix("Tỉnh ")
            .removePrefix("tỉnh ")
            .removePrefix("Province of ")
            .let { stripped ->
                val sk = stripped.lowercase(Locale.ROOT)
                PROVINCE_NORMALIZATION[sk] ?: stripped
            }
    }

    private fun reverseFromNominatim(lat: Double, lon: Double): String? = try {
        val url = "https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=$lat&lon=$lon&zoom=16&accept-language=vi&addressdetails=1"
        val obj = JSONObject(httpGet(url))
        val addr = obj.optJSONObject("address") ?: return null
        val ward = pickWard(addr)
        val province = pickProvince(addr)
        if (ward.isNullOrBlank() && province.isNullOrBlank()) null
        else formatWardAndProvince(ward, province)
    } catch (_: Throwable) {
        null
    }

    private fun reverseFromBigDataCloud(lat: Double, lon: Double): String? = try {
        val url = "https://api.bigdatacloud.net/data/reverse-geocode-client?latitude=$lat&longitude=$lon&localityLanguage=vi"
        val obj = JSONObject(httpGet(url))
        val wardCandidates = listOf(
            obj.optString("locality"),
            extractAdminName(obj.optJSONObject("localityInfo"), orderMin = 8, orderMax = 10)
        )
        val ward = wardCandidates.firstOrNull { !it.isNullOrBlank() }
        val provinceCandidates = listOf(
            obj.optString("city"),
            obj.optString("principalSubdivision")
        )
        val province = provinceCandidates.firstOrNull { !it.isNullOrBlank() }
        if (ward.isNullOrBlank() && province.isNullOrBlank()) null
        else formatWardAndProvince(ward, province)
    } catch (_: Throwable) {
        null
    }

    private fun extractAdminName(localityInfo: JSONObject?, orderMin: Int, orderMax: Int): String? {
        val arr = localityInfo?.optJSONArray("administrative") ?: return null
        var best: String? = null
        var bestOrder = -1
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val order = item.optInt("order", -1)
            val name = item.optString("name").trim()
            if (order in orderMin..orderMax && name.isNotBlank() && order >= bestOrder) {
                bestOrder = order
                best = name
            }
        }
        return best
    }

    private fun reverseFromAndroidGeocoder(context: Context, lat: Double, lon: Double): String? = try {
        @Suppress("DEPRECATION")
        val list = Geocoder(context, Locale("vi", "VN")).getFromLocation(lat, lon, 1)
        val addr = list?.firstOrNull() ?: return null
        val ward = listOf(addr.subLocality, addr.thoroughfare?.takeIf { it.startsWith("Phường") || it.startsWith("Xã") }, addr.subAdminArea)
            .firstOrNull { !it.isNullOrBlank() }
        val province = listOf(addr.adminArea, addr.locality)
            .firstOrNull { !it.isNullOrBlank() }
        if (ward.isNullOrBlank() && province.isNullOrBlank()) null
        else formatWardAndProvince(ward, province)
    } catch (_: Throwable) {
        null
    }

    private fun searchNominatim(query: String): List<CityOption> = try {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://nominatim.openstreetmap.org/search?q=$encoded&format=jsonv2&addressdetails=1&countrycodes=vn&limit=8&accept-language=vi"
        val arr = JSONArray(httpGet(url))
        val out = ArrayList<CityOption>(arr.length())
        val seen = HashSet<String>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val lat = obj.optString("lat").toDoubleOrNull() ?: continue
            val lon = obj.optString("lon").toDoubleOrNull() ?: continue
            val addr = obj.optJSONObject("address")
            val ward = addr?.let { pickWard(it) } ?: obj.optString("name")
            val province = addr?.let { pickProvince(it) } ?: ""
            val formatted = formatWardAndProvince(ward, province)
            val dedupKey = formatted.lowercase(Locale.ROOT)
            if (formatted.isBlank() || !seen.add(dedupKey)) continue
            val displayRegion = listOfNotNull(
                addr?.optString("city_district")?.takeIf { it.isNotBlank() && !formatted.contains(it, true) },
                addr?.optString("county")?.takeIf { it.isNotBlank() && !formatted.contains(it, true) },
                province.takeIf { it.isNotBlank() }
            ).distinct().joinToString(", ")
            out.add(
                CityOption(
                    name = formatted,
                    region = displayRegion,
                    country = "Việt Nam",
                    latitude = lat,
                    longitude = lon
                )
            )
        }
        out
    } catch (_: Throwable) {
        emptyList()
    }

    private fun searchOpenMeteoFallback(query: String): List<CityOption> = try {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=8&language=vi&format=json"
        val json = JSONObject(httpGet(url))
        val arr = json.optJSONArray("results") ?: return emptyList()
        val out = ArrayList<CityOption>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val name = obj.optString("name")
            val region = normalizeProvince(obj.optString("admin1"))
            val formatted = if (obj.optString("country_code").equals("VN", ignoreCase = true)) {
                formatWardAndProvince(name, region)
            } else {
                name
            }
            out.add(
                CityOption(
                    name = formatted,
                    region = region,
                    country = obj.optString("country"),
                    latitude = obj.optDouble("latitude"),
                    longitude = obj.optDouble("longitude")
                )
            )
        }
        out
    } catch (_: Throwable) {
        emptyList()
    }

    private fun pickWard(addr: JSONObject): String? {
        val keys = listOf("suburb", "quarter", "neighbourhood", "village", "town", "hamlet", "city_district", "municipality", "county")
        for (k in keys) {
            val v = addr.optString(k).trim()
            if (v.isNotBlank()) return v
        }
        return null
    }

    private fun pickProvince(addr: JSONObject): String? {
        val keys = listOf("city", "state", "province", "region")
        for (k in keys) {
            val v = addr.optString(k).trim()
            if (v.isNotBlank()) return normalizeProvince(v)
        }
        return null
    }

    private fun httpGet(urlString: String): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 9_000
            readTimeout = 10_000
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept-Language", "vi,en;q=0.7")
        }
        return try {
            val code = conn.responseCode
            if (code !in 200..299) throw IllegalStateException("HTTP $code")
            BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}
