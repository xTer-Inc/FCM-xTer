package com.xter.fcmxter.weather

import android.content.Context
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
 * 100% free, zero-API-key hybrid global & post-merger Vietnam geocoder.
 * - Global search: Open-Meteo Geocoding (language=vi, auto fallback language=en)
 *   + OpenStreetMap Nominatim (accept-language=vi, User-Agent: xTerFlow/1.2.33),
 *   deduplicating matches within < 2 km and prioritizing VN ward/commune matches
 *   when query contains Vietnamese administrative keywords.
 * - Reverse geocoding: Nominatim (zoom=16) -> BigDataCloud (vi) -> Android Geocoder.
 */
object GlobalGeocoder {
    private const val USER_AGENT = "xTerFlow/1.2.33 (Android)"

    private val VN_ADMIN_KEYWORDS = listOf(
        "phường", "phuong", "xã", "xa ", "thị trấn", "thi tran",
        "quận", "quan ", "huyện", "huyen", "tp ", "tp.", "thành phố", "thanh pho"
    )

    val QUICK_VIETNAM_CITIES = listOf(
        CityOption("Huế", "Huế", "Việt Nam", 16.4637, 107.5909, "VN", "Asia/Ho_Chi_Minh"),
        CityOption("Đà Nẵng", "Đà Nẵng", "Việt Nam", 16.0544, 108.2022, "VN", "Asia/Ho_Chi_Minh"),
        CityOption("Hà Nội", "Hà Nội", "Việt Nam", 21.0285, 105.8542, "VN", "Asia/Ho_Chi_Minh"),
        CityOption("TP. Hồ Chí Minh", "TP. Hồ Chí Minh", "Việt Nam", 10.8231, 106.6297, "VN", "Asia/Ho_Chi_Minh"),
        CityOption("Nha Trang", "Khánh Hòa", "Việt Nam", 12.2388, 109.1967, "VN", "Asia/Ho_Chi_Minh"),
        CityOption("Đà Lạt", "Lâm Đồng", "Việt Nam", 11.9404, 108.4583, "VN", "Asia/Ho_Chi_Minh"),
        CityOption("Cần Thơ", "Cần Thơ", "Việt Nam", 10.0452, 105.7469, "VN", "Asia/Ho_Chi_Minh"),
        CityOption("Hải Phòng", "Hải Phòng", "Việt Nam", 20.8449, 106.6881, "VN", "Asia/Ho_Chi_Minh")
    )

    val QUICK_GLOBAL_CITIES = listOf(
        CityOption("Tokyo", "Tokyo", "Nhật Bản", 35.6762, 139.6503, "JP", "Asia/Tokyo"),
        CityOption("Seoul", "Seoul", "Hàn Quốc", 37.5665, 126.9780, "KR", "Asia/Seoul"),
        CityOption("Singapore", "Singapore", "Singapore", 1.3521, 103.8198, "SG", "Asia/Singapore"),
        CityOption("Bangkok", "Bangkok", "Thái Lan", 13.7563, 100.5018, "TH", "Asia/Bangkok"),
        CityOption("London", "England", "Vương quốc Anh", 51.5072, -0.1276, "GB", "Europe/London"),
        CityOption("Paris", "Île-de-France", "Pháp", 48.8566, 2.3522, "FR", "Europe/Paris"),
        CityOption("New York", "New York", "Hoa Kỳ", 40.7128, -74.0060, "US", "America/New_York"),
        CityOption("Sydney", "New South Wales", "Úc", -33.8688, 151.2093, "AU", "Australia/Sydney")
    )

    fun countryCodeToFlag(code: String): String {
        val clean = code.trim().uppercase(Locale.ROOT)
        if (clean.length != 2) return ""
        val first = Character.codePointAt(clean, 0) - 'A'.code + 0x1F1E6
        val second = Character.codePointAt(clean, 1) - 'A'.code + 0x1F1E6
        return String(Character.toChars(first)) + String(Character.toChars(second))
    }

    fun hasVietnamAdminKeyword(query: String): Boolean {
        val lower = query.trim().lowercase(Locale.ROOT)
        return VN_ADMIN_KEYWORDS.any { lower.contains(it) }
    }

    fun searchGlobal(query: String): List<CityOption> {
        val clean = query.trim()
        if (clean.length < 2) return emptyList()
        val prioritizeVnAdmin = hasVietnamAdminKeyword(clean)

        val openMeteoList = searchOpenMeteo(clean, "vi")
            .ifEmpty { searchOpenMeteo(clean, "en") }
        val nominatimList = searchNominatimGlobal(clean)

        val combined = if (prioritizeVnAdmin) {
            val vnNom = nominatimList.filter { it.countryCode.equals("VN", true) }
            val otherNom = nominatimList.filterNot { it.countryCode.equals("VN", true) }
            vnNom + openMeteoList + otherNom
        } else {
            openMeteoList + nominatimList
        }

        return deduplicateByDistance(combined, minDistanceMeters = 2000f).take(14)
    }

    fun reverseGeocode(context: Context, lat: Double, lon: Double): String? {
        return VietnamLocationResolver.reverseGeocodeWardProvince(context, lat, lon)
    }

    fun formatSmartLocationName(
        name: String,
        region: String,
        country: String,
        countryCode: String
    ): String {
        return if (countryCode.equals("VN", ignoreCase = true)) {
            VietnamLocationResolver.formatWardAndProvince(name, region)
        } else {
            listOf(name.trim(), region.trim(), country.trim())
                .filter { it.isNotBlank() }
                .distinctBy { it.lowercase(Locale.ROOT) }
                .joinToString(", ")
        }
    }

    private fun deduplicateByDistance(items: List<CityOption>, minDistanceMeters: Float): List<CityOption> {
        val result = ArrayList<CityOption>(items.size)
        for (candidate in items) {
            val dup = result.any { existing ->
                val dist = FloatArray(1)
                Location.distanceBetween(
                    existing.latitude, existing.longitude,
                    candidate.latitude, candidate.longitude,
                    dist
                )
                dist[0] < minDistanceMeters
            }
            if (!dup) result.add(candidate)
        }
        return result
    }

    private fun searchOpenMeteo(query: String, lang: String): List<CityOption> = try {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=15&language=$lang&format=json"
        val json = JSONObject(httpGet(url))
        val arr = json.optJSONArray("results") ?: return emptyList()
        val out = ArrayList<CityOption>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val rawName = obj.optString("name").trim()
            val rawAdmin1 = obj.optString("admin1").trim()
            val rawCountry = obj.optString("country").trim()
            val cc = obj.optString("country_code").uppercase(Locale.ROOT)
            val tz = obj.optString("timezone").ifBlank { "auto" }
            val lat = obj.optDouble("latitude")
            val lon = obj.optDouble("longitude")
            if (rawName.isBlank() || lat.isNaN() || lon.isNaN()) continue
            val normalizedRegion = if (cc == "VN") VietnamLocationResolver.normalizeProvince(rawAdmin1) else rawAdmin1
            val displayName = if (cc == "VN") {
                VietnamLocationResolver.formatWardAndProvince(rawName, normalizedRegion)
            } else {
                rawName
            }
            out.add(
                CityOption(
                    name = displayName,
                    region = normalizedRegion,
                    country = if (cc == "VN") "Việt Nam" else rawCountry,
                    latitude = lat,
                    longitude = lon,
                    countryCode = cc,
                    timezoneId = tz
                )
            )
        }
        out
    } catch (_: Throwable) {
        emptyList()
    }

    private fun searchNominatimGlobal(query: String): List<CityOption> = try {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://nominatim.openstreetmap.org/search?format=jsonv2&q=$encoded&limit=10&accept-language=vi&addressdetails=1"
        val arr = JSONArray(httpGet(url))
        val out = ArrayList<CityOption>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val lat = obj.optString("lat").toDoubleOrNull() ?: continue
            val lon = obj.optString("lon").toDoubleOrNull() ?: continue
            val addr = obj.optJSONObject("address")
            val cc = addr?.optString("country_code")?.uppercase(Locale.ROOT).orEmpty()
            val country = if (cc == "VN") "Việt Nam" else addr?.optString("country").orEmpty()
            if (cc == "VN") {
                val ward = listOf("quarter", "suburb", "neighbourhood", "village", "town", "hamlet", "city_district", "municipality", "county")
                    .mapNotNull { key -> addr?.optString(key)?.trim()?.takeIf { it.isNotBlank() } }
                    .firstOrNull() ?: obj.optString("name").trim()
                val prov = listOf("city", "state", "province", "region")
                    .mapNotNull { key -> addr?.optString(key)?.trim()?.takeIf { it.isNotBlank() } }
                    .firstOrNull().orEmpty()
                val formatted = VietnamLocationResolver.formatWardAndProvince(ward, prov)
                val regionExtra = listOfNotNull(
                    addr?.optString("city_district")?.takeIf { it.isNotBlank() && !formatted.contains(it, true) },
                    VietnamLocationResolver.normalizeProvince(prov).takeIf { it.isNotBlank() }
                ).distinct().joinToString(", ")
                out.add(
                    CityOption(
                        name = formatted,
                        region = regionExtra,
                        country = "Việt Nam",
                        latitude = lat,
                        longitude = lon,
                        countryCode = "VN",
                        timezoneId = "Asia/Ho_Chi_Minh"
                    )
                )
            } else {
                val city = listOf("city", "town", "village", "municipality", "suburb", "county")
                    .mapNotNull { key -> addr?.optString(key)?.trim()?.takeIf { it.isNotBlank() } }
                    .firstOrNull() ?: obj.optString("name").trim()
                val state = listOf("state", "region", "province")
                    .mapNotNull { key -> addr?.optString(key)?.trim()?.takeIf { it.isNotBlank() } }
                    .firstOrNull().orEmpty()
                if (city.isBlank()) continue
                out.add(
                    CityOption(
                        name = city,
                        region = state,
                        country = country,
                        latitude = lat,
                        longitude = lon,
                        countryCode = cc,
                        timezoneId = "auto"
                    )
                )
            }
        }
        out
    } catch (_: Throwable) {
        emptyList()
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
