package com.xter.fcmxter.ui.screens.weather

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xter.fcmxter.ui.components.LiquidGlassButton
import com.xter.fcmxter.ui.components.LiquidGlassModalDialog
import com.xter.fcmxter.weather.CityOption
import com.xter.fcmxter.weather.GlobalGeocoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * High-contrast Global & Post-Merger Vietnam Location Picker Modal.
 * Features 400ms debounced Open-Meteo + Nominatim hybrid search, clear button,
 * GPS shortcut, Vietnam & Global quick-pick chips, and persisted Saved/Recent locations.
 */
@Composable
fun GlobalCityPickerModal(
    currentLocationLabel: String,
    savedLocations: List<CityOption>,
    onDismiss: () -> Unit,
    onSelectCity: (CityOption) -> Unit,
    onUseCurrentLocation: () -> Unit,
    onRemoveSavedLocation: (CityOption) -> Unit
) {
    val colors = rememberWeatherColors()
    val scope = rememberCoroutineScope()

    var query by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<CityOption>>(emptyList()) }
    var feedback by remember { mutableStateOf<String?>(null) }
    var activeQuickTab by remember { mutableStateOf(0) } // 0 = Việt Nam, 1 = Quốc tế

    val modalBg = if (colors.isDark) Color(0xFF141326).copy(alpha = 0.96f) else Color(0xFFF8FAFC).copy(alpha = 0.98f)
    val modalBorder = if (colors.isDark) Color.White.copy(alpha = 0.18f) else Color(0xFF0F172A).copy(alpha = 0.14f)
    val titleColor = if (colors.isDark) Color(0xFFFFFFFF) else Color(0xFF0F172A)
    val itemColor = if (colors.isDark) Color(0xFFE5E7EB) else Color(0xFF1E293B)
    val subColor = if (colors.isDark) Color(0xFF9CA3AF) else Color(0xFF64748B)
    val rowBg = if (colors.isDark) Color.White.copy(alpha = 0.06f) else Color(0xFF0F172A).copy(alpha = 0.04f)
    val rowBorder = if (colors.isDark) Color.White.copy(alpha = 0.14f) else Color(0xFF0F172A).copy(alpha = 0.10f)

    suspend fun performSearch(rawQuery: String) {
        val clean = rawQuery.trim()
        if (clean.length < 2) {
            results = emptyList()
            feedback = if (clean.isNotEmpty()) "Nhập ít nhất 2 ký tự để tìm kiếm." else null
            isSearching = false
            return
        }
        isSearching = true
        feedback = null
        val found = withContext(Dispatchers.IO) {
            runCatching { GlobalGeocoder.searchGlobal(clean) }.getOrNull()
        }
        isSearching = false
        if (found == null) {
            results = emptyList()
            feedback = "Không thể kết nối dịch vụ tìm kiếm. Kiểm tra mạng và thử lại."
        } else {
            results = found
            feedback = if (found.isEmpty()) "Không tìm thấy địa điểm phù hợp với \"$clean\"." else null
        }
    }

    // 400ms debounced search
    LaunchedEffect(query) {
        val clean = query.trim()
        if (clean.isEmpty()) {
            results = emptyList()
            feedback = null
            isSearching = false
            return@LaunchedEffect
        }
        if (clean.length < 2) return@LaunchedEffect
        delay(400L)
        performSearch(clean)
    }

    LiquidGlassModalDialog(onDismissRequest = onDismiss) {
        Box(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .widthIn(max = 540.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(modalBg)
                .border(1.dp, modalBorder, RoundedCornerShape(26.dp))
                .clickable(enabled = false) {}
                .testTag("global_city_picker_modal")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = "Chọn vị trí toàn cầu",
                            tint = colors.accent,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Chọn thành phố / Xã phường",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = titleColor
                            )
                            Text(
                                text = "Đang dùng: $currentLocationLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = subColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("global_city_picker_close")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Đóng",
                            tint = itemColor
                        )
                    }
                }

                // Search bar + Tìm button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = {
                            Text(
                                text = "Tìm xã/phường VN hoặc thành phố toàn cầu...",
                                color = subColor,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        singleLine = true,
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(
                                    onClick = { query = "" },
                                    modifier = Modifier.testTag("global_city_picker_clear")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Xóa từ khóa",
                                        tint = subColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = titleColor,
                            unfocusedTextColor = titleColor,
                            focusedBorderColor = colors.accent,
                            unfocusedBorderColor = rowBorder,
                            focusedContainerColor = rowBg,
                            unfocusedContainerColor = rowBg,
                            cursorColor = colors.accent
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("global_city_picker_input")
                    )
                    LiquidGlassButton(
                        text = if (isSearching) "..." else "Tìm",
                        onClick = { scope.launch { performSearch(query) } },
                        leadingIcon = Icons.Rounded.Search,
                        enabled = !isSearching && query.trim().length >= 2,
                        tintColor = colors.accent,
                        cornerRadius = 14.dp,
                        minHeight = 52.dp,
                        modifier = Modifier.testTag("global_city_picker_search_btn")
                    )
                }

                // Scrollable Body
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // GPS top shortcut
                    item(key = "gps_shortcut") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 50.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.success.copy(alpha = 0.14f))
                                .border(1.dp, colors.success.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                                .clickable {
                                    onUseCurrentLocation()
                                    onDismiss()
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .testTag("global_city_picker_gps"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MyLocation,
                                contentDescription = "Vị trí hiện tại",
                                tint = colors.success,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Dùng vị trí hiện tại của máy",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = titleColor
                                )
                                Text(
                                    text = "Tự động lấy tên xã/phường Việt Nam sau sáp nhập",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = subColor
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = colors.success,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    // Loading / Feedback
                    if (isSearching) {
                        item(key = "loading") {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = colors.accent
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Đang tìm trên Open-Meteo & OpenStreetMap...",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = subColor
                                )
                            }
                        }
                    }
                    if (!feedback.isNullOrBlank() && !isSearching) {
                        item(key = "feedback") {
                            Text(
                                text = feedback.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.warning,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                            )
                        }
                    }

                    // Search Results
                    if (results.isNotEmpty()) {
                        item(key = "results_header") {
                            Text(
                                text = "Kết quả tìm kiếm (${results.size})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.accent,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                        items(
                            items = results,
                            key = { "res_${it.name}_${it.latitude}_${it.longitude}" }
                        ) { city ->
                            CityOptionRow(
                                city = city,
                                titleColor = itemColor,
                                subColor = subColor,
                                bg = rowBg,
                                border = rowBorder,
                                accent = colors.accent,
                                onClick = {
                                    onSelectCity(city)
                                    onDismiss()
                                }
                            )
                        }
                    } else {
                        // Quick-pick Vietnam & Global chips
                        item(key = "quick_pick_section") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    listOf(0 to "Việt Nam", 1 to "Quốc tế").forEach { (idx, label) ->
                                        val selected = activeQuickTab == idx
                                        Box(
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = 40.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(if (selected) colors.selectedChipBg else rowBg)
                                                .border(
                                                    1.dp,
                                                    if (selected) colors.selectedChipBorder else rowBorder,
                                                    RoundedCornerShape(12.dp)
                                                )
                                                .clickable { activeQuickTab = idx }
                                                .padding(horizontal = 14.dp, vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (selected) colors.accent else itemColor
                                            )
                                        }
                                    }
                                }

                                val quickList = if (activeQuickTab == 0) {
                                    GlobalGeocoder.QUICK_VIETNAM_CITIES
                                } else {
                                    GlobalGeocoder.QUICK_GLOBAL_CITIES
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    quickList.forEach { city ->
                                        val label = if (city.countryCode.equals("VN", true)) {
                                            city.name
                                        } else {
                                            "${city.flagEmoji} ${city.name}".trim()
                                        }
                                        Box(
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = 42.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(rowBg)
                                                .border(1.dp, rowBorder, RoundedCornerShape(14.dp))
                                                .clickable {
                                                    onSelectCity(city)
                                                    onDismiss()
                                                }
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = itemColor,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Saved / Recent Locations
                        if (savedLocations.isNotEmpty()) {
                            item(key = "saved_header") {
                                Column {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    HorizontalDivider(color = colors.divider)
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "Vị trí đã lưu / gần đây (${savedLocations.size})",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.accent
                                    )
                                }
                            }
                            items(
                                items = savedLocations,
                                key = { "saved_${it.countryCode}_${it.name}_${it.latitude}" }
                            ) { city ->
                                CityOptionRow(
                                    city = city,
                                    titleColor = itemColor,
                                    subColor = subColor,
                                    bg = rowBg,
                                    border = rowBorder,
                                    accent = colors.accent,
                                    onClick = {
                                        onSelectCity(city)
                                        onDismiss()
                                    },
                                    onDelete = { onRemoveSavedLocation(city) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CityOptionRow(
    city: CityOption,
    titleColor: Color,
    subColor: Color,
    bg: Color,
    border: Color,
    accent: Color,
    onClick: () -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val displayTitle = if (!city.countryCode.equals("VN", true) && city.flagEmoji.isNotBlank()) {
        "${city.flagEmoji} ${city.name}"
    } else {
        city.name
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 50.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(start = 14.dp, end = if (onDelete != null) 4.dp else 12.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = displayTitle,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (city.compactSubtitle.isNotBlank()) {
                Text(
                    text = city.compactSubtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = subColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (onDelete != null) {
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Xóa vị trí đã lưu",
                    tint = subColor,
                    modifier = Modifier.size(20.dp)
                )
            }
        } else {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "Chọn địa điểm",
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
