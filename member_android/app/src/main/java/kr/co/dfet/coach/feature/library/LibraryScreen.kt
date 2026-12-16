package kr.co.dfet.coach.feature.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kr.co.dfet.coach.domain.BodyPart
import kr.co.dfet.coach.domain.Difficulty
import kr.co.dfet.coach.domain.DurationRange
import kr.co.dfet.coach.domain.Exercise
import kr.co.dfet.coach.domain.ExercisePack
import kr.co.dfet.coach.domain.ExerciseTag
import kr.co.dfet.coach.domain.LibraryFilter
import kr.co.dfet.coach.domain.LibraryTab
import kr.co.dfet.coach.domain.SnackStats
import kr.co.dfet.coach.ui.components.DfPhoto
import kr.co.dfet.coach.ui.components.PhotoFill
import kr.co.dfet.coach.ui.theme.DfColor
import kr.co.dfet.coach.ui.theme.DfShape
import kr.co.dfet.coach.ui.theme.DfetTheme

/**
 * 회원 #5 라이브러리. 큰 제목 탭 '동작 · 보관함'.
 * 동작은 검색 → 운동팩 5개(모은 카드 부채꼴과 막대) → 모은 동작(부위별·상황별·시간별 칩, ㄱ~ㅎ 머리글 목록). 목록·검색은
 * 한 번이라도 해 본 동작만 보여 주고 안 한 동작은 팩의 뒷면 카드로만 남긴다. 검색어를 넣거나 즐겨찾기만 보면 운동팩을 숨긴다.
 * 보관함은 운동 기록 카드(이번 주 월~금, 운동한 횟수)와 '모아 둔 동작' 카드 둘(즐겨찾기, 어려웠던 동작: 개수와 부채꼴 미리보기).
 * 동작 상세·팩 상세·보관함 목록은 같은 탭 안에서 열리고, 운동 기록은 [onRecords]로 탭 위에 연다. iOS `LibraryView`와 같다.
 */
@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    onStart: (date: String, exerciseId: String, level: Int?) -> Unit,
    onRecords: (day: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    state.selected?.let { exercise ->
        BackHandler { viewModel.open(null) }
        ExerciseDetailScreen(
            exercise = exercise,
            isFavorite = exercise.id in state.favorites,
            plannedLevel = state.plannedLevels[exercise.id],
            record = state.record(exercise.id),
            recordFailed = state.logsError != null,
            today = viewModel.dateKey,
            onFavoriteChange = { on -> viewModel.setFavorite(exercise, on) },
            onBack = { viewModel.open(null) },
            onStart = { level -> onStart(viewModel.dateKey, exercise.id, level) },
            modifier = modifier,
            favoriteSaveFailed = state.favoriteSaveFailed,
        )
        return
    }
    state.openList?.let { list ->
        BackHandler { viewModel.openList(null) }
        StorageListScreen(list, state.exercises(list), onBack = { viewModel.openList(null) }, onOpen = viewModel::open, modifier = modifier)
        return
    }
    state.openPack?.let { pack ->
        BackHandler { viewModel.openPack(null) }
        PackScreen(pack, pack.exercises(state.all), state.collectedIds, onBack = { viewModel.openPack(null) }, onOpen = viewModel::open, modifier = modifier)
        return
    }
    LibraryContent(
        state = state,
        todayKey = viewModel.dateKey,
        onSection = viewModel::selectSection,
        onTab = viewModel::select,
        onFilter = viewModel::setFilter,
        onOpen = viewModel::open,
        onFavorite = viewModel::setFavorite,
        onPack = viewModel::openPack,
        onRecords = { onRecords(viewModel.dateKey) },
        onList = viewModel::openList,
        onRetry = viewModel::load,
        modifier = modifier,
    )
}

@Composable
private fun LibraryContent(
    state: LibraryUiState,
    todayKey: String,
    onSection: (LibrarySection) -> Unit,
    onTab: (LibraryTab) -> Unit,
    onFilter: (LibraryFilter) -> Unit,
    onOpen: (Exercise) -> Unit,
    onFavorite: (Exercise, Boolean) -> Unit,
    onPack: (ExercisePack) -> Unit,
    onRecords: () -> Unit,
    onList: (StorageList) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
        modifier = modifier.fillMaxSize().background(Color.White).statusBarsPadding().imePadding(),
    ) {
        item { SectionTabs(state.section, onSection, Modifier.padding(top = 12.dp)) }
        when (state.section) {
            LibrarySection.MOVES -> {
                item { SearchRow(state.filter, onFilter, Modifier.padding(top = 16.dp)) }
                if (!state.filter.isSearching && state.all.isNotEmpty()) {
                    val collected = state.collectedIds
                    item { SubTitle("운동팩", Modifier.padding(top = 24.dp)) }
                    items(ExercisePack.entries, key = { it.name }) { pack ->
                        val moves = pack.exercises(state.all)
                        PackCard(
                            pack = pack,
                            total = moves.size,
                            collected = moves.map { it.id }.filter { it in collected },
                            onClick = { onPack(pack) },
                            modifier = Modifier.padding(top = 12.dp),
                        )
                    }
                }
                item {
                    val title = if (state.filter.isActive) "찾은 동작 ${state.visible.size}" else "모은 동작 ${state.collected.size}"
                    SubTitle(title, Modifier.padding(top = 28.dp))
                }
                item { Tabs(state.tab, onTab, Modifier.padding(top = 10.dp)) }
                item { Chips(state.tab, state.filter, onFilter, Modifier.padding(top = 14.dp)) }
                val message = state.loadError ?: state.logsError?.takeIf { state.collected.isEmpty() } ?: when {
                    state.visible.isNotEmpty() || !state.historyLoaded -> null
                    state.collected.isEmpty() -> "아직 모은 동작이 없어요. 알림이 온 스낵을 하면 그 동작이 여기에 모여요."
                    state.filter.favoritesOnly -> "하트를 누른 동작이 없어요. 동작 상세에서 하트를 눌러 보세요."
                    else -> "조건에 맞는 동작이 없어요."
                }
                message?.let { text ->
                    item { Text(text, color = DfColor.Mute, fontSize = 14.sp, modifier = Modifier.padding(top = 18.dp)) }
                }
                state.sections.forEach { section ->
                    item(key = "initial-${section.initial}") {
                        Text(
                            section.initial,
                            color = DfColor.Mute,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 18.dp, bottom = 4.dp).semantics { heading() },
                        )
                    }
                    items(section.exercises, key = { it.id }) { exercise ->
                        MoveRow(
                            exercise = exercise,
                            isFavorite = exercise.id in state.favorites,
                            onOpen = { onOpen(exercise) },
                            onFavorite = { on -> onFavorite(exercise, on) },
                        )
                    }
                }
            }
            LibrarySection.STORAGE -> {
                state.logsError?.let { error ->
                    item {
                        Column(Modifier.padding(top = 16.dp)) {
                            Text(error, color = DfColor.Mute, fontSize = 14.sp)
                            TextButton(onClick = onRetry, modifier = Modifier.heightIn(min = 44.dp)) {
                                Text("다시 불러오기", color = DfColor.Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                item { StorageRecordsCard(state.weekdays(todayKey), state.doneCount, onRecords, Modifier.padding(top = 16.dp)) }
                item {
                    Text(
                        "모아 둔 동작",
                        color = DfColor.Mute,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 26.dp).semantics { heading() },
                    )
                }
                StorageList.entries.forEach { list ->
                    item {
                        StorageCard(list, state.exercises(list), onClick = { onList(list) }, modifier = Modifier.padding(top = 12.dp))
                    }
                }
            }
        }
    }
}

/** 라이브러리 소제목('운동팩', '모은 동작 12'). */
@Composable
private fun SubTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, color = DfColor.Ink, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, modifier = modifier.semantics { heading() })
}

/** 모은 동작 목록 한 줄: 사진(4:5), 이름, '1분 · 목·어깨', 하트. 줄을 누르면 동작 상세. iOS `MoveRow`와 같다. */
@Composable
private fun MoveRow(exercise: Exercise, isFavorite: Boolean, onOpen: () -> Unit, onFavorite: (Boolean) -> Unit) {
    val haptic = LocalHapticFeedback.current
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onOpen)
                .semantics(mergeDescendants = true) {},
        ) {
            PhotoFill(
                DfPhoto.move(exercise.id),
                Modifier.size(width = 48.dp, height = 60.dp).clip(RoundedCornerShape(10.dp)),
                alignment = Alignment.TopCenter,
                maxSidePx = 240,
            )
            Column(Modifier.weight(1f)) {
                Text(
                    exercise.title,
                    color = DfColor.Ink,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${exercise.durationMinutes}분 · ${exercise.bodyPart.label}",
                    color = DfColor.Mute,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(top = 3.dp),
                )
            }
        }
        IconButton(
            onClick = {
                haptic.performHapticFeedback(if (isFavorite) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
                onFavorite(!isFavorite)
            },
            modifier = Modifier.size(44.dp).semantics {
                contentDescription = if (isFavorite) "즐겨찾기에서 빼기" else "즐겨찾기에 넣기"
            },
        ) {
            Icon(
                if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                contentDescription = null,
                tint = if (isFavorite) DfColor.Ink else DfColor.TabInactive,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** 큰 제목 탭. 고른 쪽은 잉크색에 라임 점, 다른 쪽은 흐린 글씨. */
@Composable
private fun SectionTabs(current: LibrarySection, onSelect: (LibrarySection) -> Unit, modifier: Modifier = Modifier) {
    val haptic = LocalHapticFeedback.current
    Row(horizontalArrangement = Arrangement.spacedBy(18.dp), modifier = modifier) {
        LibrarySection.entries.forEach { section ->
            val on = section == current
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier
                    .selectable(selected = on, role = Role.Tab) {
                        if (!on) haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        onSelect(section)
                    }
                    .semantics { if (on) heading() },
            ) {
                Text(
                    section.title,
                    color = if (on) DfColor.Ink else DfColor.TabInactive,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.8).sp,
                )
                Box(Modifier.padding(bottom = 10.dp).size(7.dp).alpha(if (on) 1f else 0f).background(DfColor.Lime, CircleShape))
            }
        }
    }
}

/** 보관함 '운동 기록' 카드: 이번 주 월~금 칸(운동한 날은 진하게, 오늘은 테두리), 지금까지 운동한 횟수. iOS `StorageRecordsCard`와 같다. */
@Composable
private fun StorageRecordsCard(days: List<SnackStats.Day>, doneCount: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val done = days.filter { it.done }.map { it.label }
    val week = if (done.isEmpty()) "이번 주 평일에는 아직 안 했어요" else "이번 주 ${done.joinToString(", ")}요일에 했어요"
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(DfShape.Tile)
            .background(DfColor.Background)
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics { contentDescription = "운동 기록, $week, 지금까지 ${doneCount}번" }
            .padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("운동 기록", color = DfColor.Ink, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = DfColor.TabInactive)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            days.forEach { day ->
                val shape = RoundedCornerShape(12.dp)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 40.dp)
                        .clip(shape)
                        .background(if (day.done) DfColor.Ink else Color.White)
                        .then(
                            when {
                                day.done -> Modifier
                                day.isToday -> Modifier.border(1.5.dp, DfColor.Ink, shape)
                                else -> Modifier.border(1.dp, DfColor.Line, shape)
                            },
                        ),
                ) {
                    Text(
                        day.label,
                        color = if (day.done) Color.White else DfColor.Ink,
                        fontSize = 14.sp,
                        fontWeight = if (day.done) FontWeight.ExtraBold else FontWeight.SemiBold,
                    )
                }
            }
        }
        Text("지금까지 ${doneCount}번 운동했어요", color = DfColor.Mute, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

/**
 * 보관함 '모아 둔 동작' 카드: 이름과 개수, 한 줄 설명, 오른쪽에 앞의 세 동작 사진 부채꼴.
 * 목록이 비면 부채꼴 자리를 비워 둔다. iOS `StorageCard`와 같다.
 */
@Composable
private fun StorageCard(list: StorageList, exercises: List<Exercise>, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(DfShape.Tile)
            .background(DfColor.Background)
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics { contentDescription = "${list.title} ${exercises.size}개, ${list.summary}" }
            .padding(18.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(list.title, color = DfColor.Ink, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
                Text(
                    "${exercises.size}개",
                    color = DfColor.Mute,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.border(1.dp, DfColor.Border, DfShape.Pill).padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
            Text(list.summary, color = DfColor.Mute, fontSize = 13.5.sp, lineHeight = 19.sp)
        }
        if (exercises.isEmpty()) {
            Spacer(Modifier.size(width = 104.dp, height = 100.dp))
        } else {
            FannedCards(exercises.take(3).map { FanFace.Photo(it.id) })
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = DfColor.TabInactive)
    }
}

/** 보관함 목록(즐겨찾기, 어려웠던 동작): 라이브러리와 같은 두 줄 카드. 누르면 동작 상세. */
@Composable
private fun StorageListScreen(
    list: StorageList,
    exercises: List<Exercise>,
    onBack: () -> Unit,
    onOpen: (Exercise) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize().background(Color.White).statusBarsPadding().navigationBarsPadding()) {
        Box(Modifier.fillMaxWidth().height(52.dp), contentAlignment = Alignment.Center) {
            IconButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart).padding(start = 4.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "뒤로", tint = DfColor.Ink)
            }
            Text(
                "${list.title} ${exercises.size}",
                color = DfColor.Ink,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() },
            )
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f),
        ) {
            if (exercises.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        list.emptyText,
                        color = DfColor.Mute,
                        fontSize = 15.sp,
                        modifier = Modifier.fillMaxWidth().background(DfColor.Background, DfShape.Card).padding(16.dp),
                    )
                }
            }
            items(exercises, key = { it.id }) { exercise ->
                LibraryCard(exercise, onClick = { onOpen(exercise) })
            }
        }
    }
}

@Composable
private fun SearchRow(filter: LibraryFilter, onFilter: (LibraryFilter) -> Unit, modifier: Modifier = Modifier) {
    val haptic = LocalHapticFeedback.current
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .weight(1f)
                .height(46.dp)
                .background(DfColor.Background, RoundedCornerShape(14.dp))
                .padding(start = 14.dp, end = 4.dp),
        ) {
            Icon(Icons.Filled.Search, contentDescription = null, tint = DfColor.Mute, modifier = Modifier.size(20.dp))
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (filter.query.isEmpty()) Text("동작 이름으로 찾기", color = DfColor.Mute, fontSize = 15.sp)
                BasicTextField(
                    value = filter.query,
                    onValueChange = { onFilter(filter.copy(query = it)) },
                    singleLine = true,
                    textStyle = TextStyle(color = DfColor.Ink, fontSize = 15.sp),
                    cursorBrush = SolidColor(DfColor.Ink),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = "동작 이름으로 찾기" },
                )
            }
            if (filter.query.isNotEmpty()) {
                IconButton(onClick = { onFilter(filter.copy(query = "")) }, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Filled.Clear, contentDescription = "검색어 지우기", tint = DfColor.TabInactive)
                }
            } else {
                Spacer(Modifier.width(10.dp))
            }
        }
        val on = filter.favoritesOnly
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(if (on) DfColor.Ink else DfColor.Background)
                .toggleable(value = on, role = Role.Switch) {
                    haptic.performHapticFeedback(if (it) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
                    onFilter(filter.copy(favoritesOnly = it))
                }
                .semantics { contentDescription = "즐겨찾기만 보기" },
        ) {
            Icon(
                if (on) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                contentDescription = null,
                tint = if (on) Color.White else DfColor.Ink,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** 밑줄 탭(부위별·상황별·시간별). 밑줄은 글자 폭만큼. */
@Composable
private fun Tabs(current: LibraryTab, onSelect: (LibraryTab) -> Unit, modifier: Modifier = Modifier) {
    val haptic = LocalHapticFeedback.current
    Box(modifier.fillMaxWidth()) {
        Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(1.dp).background(DfColor.Line))
        Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
            LibraryTab.entries.forEach { tab ->
                val on = tab == current
                Column(
                    Modifier
                        .width(IntrinsicSize.Max)
                        .selectable(selected = on, role = Role.Tab) {
                            if (!on) haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            onSelect(tab)
                        },
                ) {
                    Text(
                        tab.label,
                        color = if (on) DfColor.Ink else DfColor.Mute,
                        fontSize = 16.sp,
                        fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.padding(top = 8.dp, bottom = 9.dp),
                    )
                    Box(Modifier.fillMaxWidth().height(2.dp).background(if (on) DfColor.Ink else Color.Transparent))
                }
            }
        }
    }
}

/** 지금 탭의 칩. '전체'가 먼저 오고, 고른 칩은 라임. */
@Composable
private fun Chips(tab: LibraryTab, filter: LibraryFilter, onFilter: (LibraryFilter) -> Unit, modifier: Modifier = Modifier) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.horizontalScroll(rememberScrollState()).padding(vertical = 1.dp),
    ) {
        when (tab) {
            LibraryTab.BODY_PART -> {
                Chip("전체", filter.bodyPart == null) { onFilter(filter.copy(bodyPart = null)) }
                BodyPart.entries.forEach { part ->
                    Chip(part.label, filter.bodyPart == part) { onFilter(filter.copy(bodyPart = part)) }
                }
            }
            LibraryTab.SITUATION -> {
                Chip("전체", filter.tag == null) { onFilter(filter.copy(tag = null)) }
                ExerciseTag.entries.forEach { tag ->
                    Chip(tag.label, filter.tag == tag) { onFilter(filter.copy(tag = tag)) }
                }
            }
            LibraryTab.DURATION -> {
                Chip("전체", filter.duration == null) { onFilter(filter.copy(duration = null)) }
                DurationRange.entries.forEach { range ->
                    Chip(range.label, filter.duration == range) { onFilter(filter.copy(duration = range)) }
                }
            }
        }
    }
}

@Composable
private fun Chip(label: String, on: Boolean, onClick: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    Text(
        label,
        color = DfColor.Ink,
        fontSize = 14.sp,
        fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
        modifier = Modifier
            .clip(DfShape.Pill)
            .background(if (on) DfColor.Lime else Color.White)
            .border(1.dp, if (on) Color.Transparent else DfColor.Line, DfShape.Pill)
            .selectable(selected = on, role = Role.RadioButton) {
                if (!on) haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                onClick()
            }
            .padding(horizontal = 15.dp, vertical = 8.dp),
    )
}

/** 라이브러리 카드: 동작 사진(4:5, 오른쪽 위에 시간) 아래에 이름과 부위·난이도. 보관함 목록과 홈 즐겨찾기가 쓴다. */
@Composable
fun LibraryCard(exercise: Exercise, onClick: () -> Unit, modifier: Modifier = Modifier) {
    // 동작 사진은 밝은 스튜디오 바탕에 사람이 세로 대부분을 차지해, 글자를 사진 위가 아니라 아래에 둔다.
    Column(modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Box(Modifier.fillMaxWidth().aspectRatio(4f / 5f).clip(DfShape.Tile)) {
            PhotoFill(DfPhoto.move(exercise.id), Modifier.matchParentSize())
            Text(
                "${exercise.durationMinutes}분",
                color = DfColor.Ink,
                fontSize = 12.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .background(Color.White, DfShape.Pill)
                    .padding(horizontal = 9.dp, vertical = 4.dp),
            )
        }
        Text(
            exercise.title,
            color = DfColor.Ink,
            fontSize = 15.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 10.dp),
        )
        Text(
            "${exercise.bodyPart.label} · ${exercise.difficulty.label}",
            color = DfColor.Mute,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun LibraryPreview() {
    val ex = { id: String, title: String, sec: Int, part: BodyPart, d: Difficulty -> Exercise(id, title, sec, part, d) }
    val all = listOf(
        ex("chair-squat", "의자 스쿼트", 180, BodyPart.LOWER_BODY, Difficulty.NORMAL),
        ex("wall-push-up", "벽 푸시업", 120, BodyPart.UPPER_BODY, Difficulty.EASY),
        ex("calf-raise", "까치발 들기", 60, BodyPart.LOWER_BODY, Difficulty.EASY),
        ex("seated-back-twist", "앉아서 허리 돌리기", 150, BodyPart.BACK, Difficulty.EASY),
    )
    DfetTheme {
        LibraryContent(
            state = LibraryUiState(all = all, favorites = setOf("chair-squat")),
            todayKey = "2027-03-18",
            onSection = {},
            onTab = {},
            onFilter = {},
            onOpen = {},
            onFavorite = { _, _ -> },
            onPack = {},
            onRecords = {},
            onList = {},
            onRetry = {},
        )
    }
}
