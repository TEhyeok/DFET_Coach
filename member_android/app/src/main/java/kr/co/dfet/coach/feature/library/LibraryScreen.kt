package kr.co.dfet.coach.feature.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kr.co.dfet.coach.domain.BodyPart
import kr.co.dfet.coach.domain.Difficulty
import kr.co.dfet.coach.domain.DurationRange
import kr.co.dfet.coach.domain.Exercise
import kr.co.dfet.coach.domain.ExerciseTag
import kr.co.dfet.coach.domain.LibraryFilter
import kr.co.dfet.coach.domain.SlotPlan
import kr.co.dfet.coach.ui.theme.DfColor

/** 회원 #5 운동 목록. 운동을 누르면 회원 #6 상세가 같은 탭 안에서 열린다. */
@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    onStart: (date: String, exerciseId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    state.selected?.let { exercise ->
        BackHandler { viewModel.open(null) }
        ExerciseDetailScreen(
            exercise = exercise,
            onBack = { viewModel.open(null) },
            onStart = { onStart(viewModel.dateKey, exercise.id) },
            modifier = modifier,
        )
        return
    }
    LibraryContent(state, viewModel::setFilter, viewModel::open, viewModel::toggleFavorite, modifier)
}

@Composable
private fun LibraryContent(
    state: LibraryUiState,
    onFilter: (LibraryFilter) -> Unit,
    onOpen: (Exercise) -> Unit,
    onToggleFavorite: (Exercise) -> Unit,
    modifier: Modifier = Modifier,
) {
    val filter = state.filter
    LazyColumn(
        modifier = modifier.fillMaxSize().background(DfColor.Background),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Text("운동", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = DfColor.Text) }
        item {
            OutlinedTextField(
                value = filter.query,
                onValueChange = { onFilter(filter.copy(query = it)) },
                placeholder = { Text("운동 이름 검색") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = DfColor.Surface,
                    focusedContainerColor = DfColor.Surface,
                    unfocusedBorderColor = DfColor.Border,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item { BodyPartChips(filter.bodyPart) { onFilter(filter.copy(bodyPart = it)) } }
        item { FilterMenus(filter, onFilter) }
        if (filter.isEmpty && state.thisWeek.isNotEmpty()) {
            item { ThisWeek(state.thisWeek, onOpen) }
        }
        item {
            Text("전체 운동", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = DfColor.Text, modifier = Modifier.padding(top = 4.dp))
        }
        val message = state.loadError ?: if (state.visible.isEmpty()) "조건에 맞는 운동이 없어요." else null
        message?.let { item { Text(it, fontSize = 14.sp, color = DfColor.TextSecondary) } }
        items(state.visible, key = { it.id }) { exercise ->
            ExerciseRow(exercise, exercise.id in state.favorites, onOpen, onToggleFavorite)
        }
    }
}

@Composable
private fun BodyPartChips(selected: BodyPart?, onSelect: (BodyPart?) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
        PartChip("전체", selected == null) { onSelect(null) }
        BodyPart.entries.forEach { part -> PartChip(part.label, selected == part) { onSelect(part) } }
    }
}

@Composable
private fun PartChip(label: String, on: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = on,
        onClick = onClick,
        label = { Text(label, fontWeight = FontWeight.SemiBold) },
        shape = RoundedCornerShape(999.dp),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = DfColor.Surface,
            labelColor = DfColor.Text,
            selectedContainerColor = DfColor.Navy,
            selectedLabelColor = Color.White,
        ),
        modifier = Modifier.height(38.dp),
    )
}

@Composable
private fun FilterMenus(filter: LibraryFilter, onFilter: (LibraryFilter) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        MenuButton("시간", filter.duration, DurationRange.entries, { it.label }) { onFilter(filter.copy(duration = it)) }
        MenuButton("난이도", filter.difficulty, Difficulty.entries, { it.label }) { onFilter(filter.copy(difficulty = it)) }
        MenuButton("장소", filter.tag, ExerciseTag.entries, { it.label }) { onFilter(filter.copy(tag = it)) }
        Spacer(Modifier.weight(1f))
        PartChip("즐겨찾기", filter.favoritesOnly) { onFilter(filter.copy(favoritesOnly = !filter.favoritesOnly)) }
    }
}

@Composable
private fun <T> MenuButton(title: String, selected: T?, options: List<T>, label: (T) -> String, onPick: (T?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Text(
            text = (selected?.let(label) ?: title) + " ▾",
            fontSize = 13.sp,
            color = DfColor.Text,
            modifier = Modifier
                .background(DfColor.Surface, RoundedCornerShape(10.dp))
                .border(1.dp, DfColor.Border, RoundedCornerShape(10.dp))
                .clickable(role = Role.DropdownList) { open = true }
                .padding(horizontal = 10.dp, vertical = 9.dp),
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text("전체") }, onClick = { onPick(null); open = false })
            options.forEach { option ->
                DropdownMenuItem(text = { Text(label(option)) }, onClick = { onPick(option); open = false })
            }
        }
    }
}

@Composable
private fun ThisWeek(plans: List<SlotPlan>, onOpen: (Exercise) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("이번 주 운동", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = DfColor.Text)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            plans.forEach { plan ->
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .background(DfColor.Surface, RoundedCornerShape(12.dp))
                        .border(1.dp, DfColor.Border, RoundedCornerShape(12.dp))
                        .clickable { onOpen(plan.exercise) },
                ) {
                    Box(Modifier.fillMaxWidth().height(60.dp).background(DfColor.ChipMuted, RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)))
                    Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                        Text(plan.slot.label, fontSize = 12.sp, color = DfColor.TextSecondary)
                        Text(plan.exercise.title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = DfColor.Text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun ExerciseRow(exercise: Exercise, isFavorite: Boolean, onOpen: (Exercise) -> Unit, onToggleFavorite: (Exercise) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(DfColor.Surface, RoundedCornerShape(14.dp))
            .border(1.dp, DfColor.Border, RoundedCornerShape(14.dp))
            .padding(10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f).heightIn(min = 64.dp).clickable { onOpen(exercise) },
        ) {
            Box(Modifier.size(64.dp).background(DfColor.ChipMuted, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = DfColor.TextSecondary)
            }
            Column {
                Text(exercise.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = DfColor.Text)
                Text(exercise.summary, fontSize = 13.sp, color = DfColor.TextSecondary)
            }
        }
        IconButton(onClick = { onToggleFavorite(exercise) }) {
            Icon(
                if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                contentDescription = if (isFavorite) "즐겨찾기에서 빼기" else "즐겨찾기에 추가",
                tint = if (isFavorite) DfColor.Navy else DfColor.TextSecondary,
            )
        }
    }
}
