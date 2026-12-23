package com.example.datealarm.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.datealarm.ui.theme.BorderDefault
import com.example.datealarm.ui.theme.BrandPrimary
import com.example.datealarm.ui.theme.BrandPrimaryBorder
import com.example.datealarm.ui.theme.BrandPrimaryDark
import com.example.datealarm.ui.theme.BrandPrimaryTint
import com.example.datealarm.ui.theme.SurfaceBg
import com.example.datealarm.ui.theme.SurfaceCard
import com.example.datealarm.ui.theme.SurfaceVariant
import com.example.datealarm.ui.theme.TextOnPrimary
import com.example.datealarm.ui.theme.TextPrimary
import com.example.datealarm.ui.theme.TextSecondary
import com.example.datealarm.ui.theme.TextTertiary
import com.example.datealarm.ui.theme.WenjiRadius
import com.example.datealarm.ui.theme.WenjiTextStyles
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/**
 * 一级页面顶部标题栏：左侧 8×22dp 品牌橙竖条 + 24sp Bold 主标题，固定 44dp 高度防切换抖动。
 */
@Composable
fun WenjiPageTitleBar(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(8.dp)
                    .height(22.dp)
                    .clip(RoundedCornerShape(WenjiRadius.Xs))
                    .background(BrandPrimary)
            )
            Text(
                text = title,
                style = WenjiTextStyles.PageTitle,
                color = TextPrimary
            )
        }
        trailing?.invoke()
    }
}

/**
 * 一体化分段控制器（3 等分 / 4 等分）：浅灰轨道 #EEF0F3 + 纯白悬浮选中胶囊 + 柔和阴影。
 */
@Composable
fun WenjiSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(WenjiRadius.Md),
        color = SurfaceVariant
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            options.forEachIndexed { index, label ->
                val selected = index == selectedIndex
                val shape = RoundedCornerShape(WenjiRadius.Sm)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .then(
                            if (selected) {
                                Modifier
                                    .shadow(
                                        elevation = 2.dp,
                                        shape = shape,
                                        ambientColor = Color(0x14171A24),
                                        spotColor = Color(0x14171A24)
                                    )
                                    .clip(shape)
                                    .background(SurfaceCard)
                            } else {
                                Modifier.clip(shape)
                            }
                        )
                        .clickable { onSelect(index) }
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = if (selected) WenjiTextStyles.CaptionBold else WenjiTextStyles.CaptionMedium,
                        color = if (selected) BrandPrimary else TextSecondary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * 单列 Compose 吸附滚轮（固定 3×40dp 行高，选中项始终正中）。
 * 支持 circular = true 开启无限循环滚动（用于「时」「分」），且循环越界时绝不联动上级列。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SnapWheelColumn(
    items: List<String>,
    selectedIndex: Int,
    onIndexChanged: (Int) -> Unit,
    modifier: Modifier = Modifier,
    circular: Boolean = false,
    trailingBoundaryHint: String? = null
) {
    val itemHeight = 40.dp
    val count = items.size.coerceAtLeast(1)
    val safeIndex = selectedIndex.coerceIn(0, count - 1)
    val latestSelectedIndex by rememberUpdatedState(safeIndex)
    val latestOnIndexChanged by rememberUpdatedState(onIndexChanged)

    val virtualCount = if (circular) count * 400 else count
    val centerBase = if (circular) {
        val half = virtualCount / 2
        half - (half % count)
    } else {
        0
    }
    val initialVirtualIndex = centerBase + safeIndex

    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialVirtualIndex)
    val flingBehavior = rememberSnapFlingBehavior(lazyListState = listState)
    val scope = rememberCoroutineScope()

    val visualCenterVirtualIndex by remember(virtualCount, circular) {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val visible = layoutInfo.visibleItemsInfo
            if (visible.isEmpty()) {
                initialVirtualIndex
            } else {
                val centerY = layoutInfo.viewportStartOffset + layoutInfo.viewportSize.height / 2
                val closest = visible.minByOrNull {
                    kotlin.math.abs((it.offset + it.size / 2) - centerY)
                }
                val rawIdx = closest?.index ?: initialVirtualIndex
                rawIdx.coerceIn(0, virtualCount - 1)
            }
        }
    }

    // 仅当外部状态变更（如快捷预设、智能识别）导致与当前视觉居中项不一致时才滚动对齐
    LaunchedEffect(safeIndex) {
        if (!listState.isScrollInProgress) {
            val currentVirtual = visualCenterVirtualIndex
            val currentReal = ((currentVirtual % count) + count) % count
            if (currentReal != safeIndex) {
                val targetVirtual = if (circular) {
                    var delta = safeIndex - currentReal
                    if (delta > count / 2) delta -= count
                    if (delta < -count / 2) delta += count
                    (currentVirtual + delta).coerceIn(count, virtualCount - count - 1)
                } else {
                    safeIndex
                }
                listState.animateScrollToItem(targetVirtual)
            }
        }
    }

    LaunchedEffect(listState, count, circular) {
        snapshotFlow { listState.isScrollInProgress }
            .distinctUntilChanged()
            .filter { !it }
            .collect {
                val layoutInfo = listState.layoutInfo
                val centerY = layoutInfo.viewportStartOffset + layoutInfo.viewportSize.height / 2
                val closest = layoutInfo.visibleItemsInfo.minByOrNull {
                    kotlin.math.abs((it.offset + it.size / 2) - centerY)
                }
                if (closest != null) {
                    if (circular) {
                        val realTarget = ((closest.index % count) + count) % count
                        if (realTarget != latestSelectedIndex) {
                            latestOnIndexChanged(realTarget)
                        }
                    } else {
                        val maxIdx = count - 1
                        val target = closest.index.coerceIn(0, maxIdx)
                        // 若滑到了底部边界提示行，自动回弹回最后一个有效选项
                        if (closest.index > maxIdx) {
                            listState.animateScrollToItem(maxIdx)
                        }
                        if (target != latestSelectedIndex) {
                            latestOnIndexChanged(target)
                        }
                    }
                }
            }
    }

    LazyColumn(
        state = listState,
        flingBehavior = flingBehavior,
        contentPadding = PaddingValues(vertical = itemHeight),
        modifier = modifier.height(itemHeight * 3)
    ) {
        items(virtualCount) { virtualIdx ->
            val realIdx = if (circular) virtualIdx % count else virtualIdx
            val isSelected = virtualIdx == visualCenterVirtualIndex
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(itemHeight)
                    .clickable {
                        latestOnIndexChanged(realIdx)
                        scope.launch { listState.animateScrollToItem(virtualIdx) }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = items[realIdx],
                    style = if (isSelected) WenjiTextStyles.CardTitle else WenjiTextStyles.BodyRegular,
                    color = if (isSelected) BrandPrimaryDark else TextTertiary.copy(alpha = 0.78f),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (!circular && trailingBoundaryHint != null) {
            item(key = "boundary_hint") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(itemHeight),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = trailingBoundaryHint,
                        style = WenjiTextStyles.CaptionRegular,
                        color = TextTertiary.copy(alpha = 0.55f),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * 计算最早可选的未来 5 分钟整点槽位（禁止选择已经过去的时间）。
 */
fun earliestFutureSlot(now: LocalDateTime = LocalDateTime.now()): LocalDateTime {
    val next = now.plusMinutes(1).withSecond(0).withNano(0)
    val rem = next.minute % 5
    return if (rem == 0) next else next.plusMinutes((5 - rem).toLong())
}

/**
 * 闻记 2.1 三列日期时间滚轮（02A）：带「日期 / 时 / 分」列头 + 底层纯白橙框高亮卡片。
 * 自动过滤并禁止选择已经过去的日期、小时与分钟。
 */
@Composable
fun WenjiDateTimeWheelPicker(
    dateTime: LocalDateTime,
    onDateTimeChange: (LocalDateTime) -> Unit,
    modifier: Modifier = Modifier
) {
    val earliest = remember(dateTime.toLocalDate()) { earliestFutureSlot() }
    val minDate = earliest.toLocalDate()
    val today = remember { LocalDate.now() }
    val daysCount = 365
    val mdFmt = remember { DateTimeFormatter.ofPattern("M/d") }
    val cnMdFmt = remember { DateTimeFormatter.ofPattern("M月d日") }
    val nextYearFmt = remember { DateTimeFormatter.ofPattern("yy年M月d日") }
    val dateLabels = remember(minDate, today) {
        List(daysCount) { idx ->
            val d = minDate.plusDays(idx.toLong())
            val shortMd = d.format(mdFmt)
            val diffFromToday = ChronoUnit.DAYS.between(today, d).toInt()
            when (diffFromToday) {
                0 -> "今天 $shortMd"
                1 -> "明天 $shortMd"
                2 -> "后天 $shortMd"
                else -> if (d.year == today.year) d.format(cnMdFmt) else d.format(nextYearFmt)
            }
        }
    }

    val clampedDateTime = if (dateTime.isBefore(earliest)) earliest else dateTime
    val selectedDayIndex = ChronoUnit.DAYS.between(minDate, clampedDateTime.toLocalDate())
        .toInt()
        .coerceIn(0, daysCount - 1)
    val isEarliestDay = clampedDateTime.toLocalDate() == minDate

    val availableHours = remember(isEarliestDay, earliest.hour) {
        val startHour = if (isEarliestDay) earliest.hour else 0
        (startHour..23).toList()
    }
    val hourLabels = remember(availableHours) {
        availableHours.map { String.format("%02d时", it) }
    }
    val selectedHourIndex = availableHours.indexOf(clampedDateTime.hour).coerceAtLeast(0)
    val isEarliestHour = isEarliestDay && availableHours[selectedHourIndex] == earliest.hour

    val availableMinutes = remember(isEarliestHour, earliest.minute) {
        val startMin = if (isEarliestHour) earliest.minute else 0
        (startMin..55 step 5).toList()
    }
    val minuteLabels = remember(availableMinutes) {
        availableMinutes.map { String.format("%02d分", it) }
    }
    val alignedMin = (clampedDateTime.minute / 5) * 5
    val selectedMinuteIndex = availableMinutes.indexOf(alignedMin).let { idx ->
        if (idx >= 0) idx else 0
    }

    val latestDateTime by rememberUpdatedState(clampedDateTime)
    val latestOnDateTimeChange by rememberUpdatedState(onDateTimeChange)

    fun clampToFuture(candidate: LocalDateTime): LocalDateTime {
        val currentEarliest = earliestFutureSlot()
        return if (candidate.isBefore(currentEarliest)) currentEarliest else candidate
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(WenjiRadius.Lg),
        color = SurfaceBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // 列头：日期 / 时 / 分（比例 1.5 : 1 : 1）
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "日期",
                    style = WenjiTextStyles.LabelBadge,
                    color = TextTertiary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1.5f)
                )
                Text(
                    text = "时",
                    style = WenjiTextStyles.LabelBadge,
                    color = TextTertiary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "分",
                    style = WenjiTextStyles.LabelBadge,
                    color = TextTertiary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }

            // 滚轮舞台：底层纯白橙框高亮带居中包裹第 2 行
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp),
                contentAlignment = Alignment.Center
            ) {
                val hlShape = RoundedCornerShape(WenjiRadius.Sm)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .shadow(
                            elevation = 2.dp,
                            shape = hlShape,
                            ambientColor = Color(0x14171A24),
                            spotColor = Color(0x14171A24)
                        )
                        .clip(hlShape)
                        .background(SurfaceCard)
                        .border(1.dp, BrandPrimaryBorder, hlShape)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SnapWheelColumn(
                        items = dateLabels,
                        selectedIndex = selectedDayIndex,
                        onIndexChanged = { newIdx ->
                            val nextDate = minDate.plusDays(newIdx.toLong())
                            latestOnDateTimeChange(
                                clampToFuture(LocalDateTime.of(nextDate, latestDateTime.toLocalTime()))
                            )
                        },
                        circular = false,
                        modifier = Modifier.weight(1.5f)
                    )
                    key(isEarliestDay, availableHours.firstOrNull()) {
                        SnapWheelColumn(
                            items = hourLabels,
                            selectedIndex = selectedHourIndex,
                            onIndexChanged = { newHourIdx ->
                                val h = availableHours.getOrElse(newHourIdx) { availableHours.first() }
                                latestOnDateTimeChange(clampToFuture(latestDateTime.withHour(h)))
                            },
                            circular = !isEarliestDay,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    key(isEarliestHour, availableMinutes.firstOrNull()) {
                        SnapWheelColumn(
                            items = minuteLabels,
                            selectedIndex = selectedMinuteIndex,
                            onIndexChanged = { newMinIdx ->
                                val m = availableMinutes.getOrElse(newMinIdx) { availableMinutes.first() }
                                latestOnDateTimeChange(clampToFuture(latestDateTime.withMinute(m)))
                            },
                            circular = !isEarliestHour,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

/**
 * 闻记 2.1 单列日期滚轮（02B 记事件）：选中项始终居中，触达今天时下方展示「仅支持今天及以前」。
 */
@Composable
fun WenjiDateOnlyWheelPicker(
    selectedDate: LocalDate,
    onDateChange: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val today = remember { LocalDate.now() }
    val daysCount = 90
    val startDate = remember(today) { today.minusDays((daysCount - 1).toLong()) }
    val mdFmt = remember { DateTimeFormatter.ofPattern("M月d日") }
    val fullFmt = remember { DateTimeFormatter.ofPattern("yyyy年M月d日") }
    val dateLabels = remember(today) {
        List(daysCount) { idx ->
            val d = startDate.plusDays(idx.toLong())
            when (d) {
                today -> "今天 · ${d.format(mdFmt)}"
                today.minusDays(1) -> "昨天 · ${d.format(mdFmt)}"
                today.minusDays(2) -> "前天 · ${d.format(mdFmt)}"
                else -> if (d.year == today.year) d.format(mdFmt) else d.format(fullFmt)
            }
        }
    }
    val selectedDayIndex = ChronoUnit.DAYS.between(startDate, selectedDate)
        .toInt()
        .coerceIn(0, daysCount - 1)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(WenjiRadius.Lg),
        color = SurfaceBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "事件日期",
                style = WenjiTextStyles.LabelBadge,
                color = TextTertiary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp),
                contentAlignment = Alignment.Center
            ) {
                val hlShape = RoundedCornerShape(WenjiRadius.Sm)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .shadow(
                            elevation = 2.dp,
                            shape = hlShape,
                            ambientColor = Color(0x14171A24),
                            spotColor = Color(0x14171A24)
                        )
                        .clip(hlShape)
                        .background(SurfaceCard)
                        .border(1.dp, BrandPrimaryBorder, hlShape)
                )

                SnapWheelColumn(
                    items = dateLabels,
                    selectedIndex = selectedDayIndex,
                    onIndexChanged = { newIdx ->
                        onDateChange(startDate.plusDays(newIdx.toLong()))
                    },
                    trailingBoundaryHint = "仅支持今天及以前",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

/**
 * 闻记 2.1 品牌定制历史日期日历弹窗（02C）：对应工作日志「更早」选择。
 */
@Composable
fun WenjiDatePickerDialog(
    initialDate: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit
) {
    val today = remember { LocalDate.now() }
    val clampedInitial = remember(initialDate, today) {
        if (initialDate.isAfter(today)) today else initialDate
    }
    var tempSelectedEpochDay by rememberSaveable(clampedInitial.toEpochDay()) {
        mutableStateOf(clampedInitial.toEpochDay())
    }
    val tempSelected = LocalDate.ofEpochDay(tempSelectedEpochDay)
    var visibleMonthIso by rememberSaveable(clampedInitial.toEpochDay()) {
        mutableStateOf(YearMonth.from(clampedInitial).toString())
    }
    val visibleMonth = remember(visibleMonthIso) {
        runCatching { YearMonth.parse(visibleMonthIso) }.getOrDefault(YearMonth.from(tempSelected))
    }
    val currentMonth = remember(today) { YearMonth.from(today) }
    val canGoNext = visibleMonth.isBefore(currentMonth)

    val weekdayName = when (tempSelected.dayOfWeek) {
        DayOfWeek.MONDAY -> "周一"
        DayOfWeek.TUESDAY -> "周二"
        DayOfWeek.WEDNESDAY -> "周三"
        DayOfWeek.THURSDAY -> "周四"
        DayOfWeek.FRIDAY -> "周五"
        DayOfWeek.SATURDAY -> "周六"
        DayOfWeek.SUNDAY -> "周日"
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(WenjiRadius.Xl),
            color = SurfaceCard,
            shadowElevation = 12.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "选择日志日期（仅限今天及以前）",
                        style = WenjiTextStyles.CaptionBold,
                        color = BrandPrimary
                    )
                    Text(
                        text = "${tempSelected.format(DateTimeFormatter.ofPattern("yyyy年M月d日"))} · $weekdayName",
                        style = WenjiTextStyles.ModalTitle,
                        color = TextPrimary
                    )
                }

                HorizontalDivider(color = BorderDefault)

                // 月份切换行
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${visibleMonth.year}年 ${visibleMonth.monthValue}月",
                        style = WenjiTextStyles.BodyBold,
                        color = TextPrimary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            onClick = { visibleMonthIso = visibleMonth.minusMonths(1).toString() },
                            shape = RoundedCornerShape(WenjiRadius.Sm),
                            color = SurfaceBg
                        ) {
                            Box(
                                modifier = Modifier.size(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("‹", style = WenjiTextStyles.BodyBold, color = TextPrimary)
                            }
                        }
                        Surface(
                            onClick = { if (canGoNext) visibleMonthIso = visibleMonth.plusMonths(1).toString() },
                            shape = RoundedCornerShape(WenjiRadius.Sm),
                            color = SurfaceBg
                        ) {
                            Box(
                                modifier = Modifier.size(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "›",
                                    style = WenjiTextStyles.BodyBold,
                                    color = if (canGoNext) TextPrimary else TextTertiary.copy(alpha = 0.45f)
                                )
                            }
                        }
                    }
                }

                // 星期头
                Row(modifier = Modifier.fillMaxWidth()) {
                    listOf("日", "一", "二", "三", "四", "五", "六").forEach { w ->
                        Text(
                            text = w,
                            style = WenjiTextStyles.LabelBadge,
                            color = TextTertiary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // 日期网格
                val firstDay = visibleMonth.atDay(1)
                val leadingBlanks = firstDay.dayOfWeek.value % 7 // Sunday=0
                val totalDays = visibleMonth.lengthOfMonth()
                val cells = buildList<LocalDate?> {
                    repeat(leadingBlanks) { add(null) }
                    for (day in 1..totalDays) add(visibleMonth.atDay(day))
                    while (size % 7 != 0) add(null)
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    cells.chunked(7).forEach { week ->
                        Row(modifier = Modifier.fillMaxWidth()) {
                            week.forEach { date ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (date != null) {
                                        val isSelected = date == tempSelected
                                        val isToday = date == today
                                        val isFuture = date.isAfter(today)
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .then(
                                                    when {
                                                        isSelected -> Modifier.background(BrandPrimary)
                                                        isToday -> Modifier
                                                            .background(BrandPrimaryTint)
                                                            .border(1.dp, BrandPrimary, CircleShape)
                                                        else -> Modifier
                                                    }
                                                )
                                                .clickable(enabled = !isFuture) { tempSelectedEpochDay = date.toEpochDay() },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = date.dayOfMonth.toString(),
                                                style = if (isSelected || isToday) WenjiTextStyles.CaptionBold else WenjiTextStyles.CaptionMedium,
                                                color = when {
                                                    isSelected -> TextOnPrimary
                                                    isToday -> BrandPrimary
                                                    isFuture -> TextTertiary.copy(alpha = 0.4f)
                                                    else -> TextPrimary
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 底部按钮行
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "取消",
                        style = WenjiTextStyles.BodyMedium,
                        color = TextSecondary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(WenjiRadius.Sm))
                            .clickable { onDismiss() }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                    Surface(
                        onClick = { onConfirm(tempSelected) },
                        shape = RoundedCornerShape(WenjiRadius.Pill),
                        color = BrandPrimary
                    ) {
                        Text(
                            text = "确定",
                            style = WenjiTextStyles.CaptionBold,
                            color = TextOnPrimary,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 9.dp)
                        )
                    }
                }
            }
        }
    }
}
