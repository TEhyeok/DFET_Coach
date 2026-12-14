package kr.co.dfet.coach.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kr.co.dfet.coach.domain.Exercise
import kr.co.dfet.coach.feature.exercise.ExerciseChips
import kr.co.dfet.coach.feature.exercise.ExerciseInstructions
import kr.co.dfet.coach.feature.exercise.ExerciseVideo
import kr.co.dfet.coach.ui.components.Pictogram
import kr.co.dfet.coach.ui.theme.DfBrush
import kr.co.dfet.coach.ui.theme.DfColor
import kr.co.dfet.coach.ui.theme.DfShape
import kr.co.dfet.coach.ui.theme.InkButton

/**
 * 회원 #6 동작 상세: 그림(영상이 생기면 영상), 시간·난이도·표시, 하는 방법, 주의사항. 하트로 즐겨찾기.
 * 하트는 바로 바뀌고, 저장에 실패하면 되돌아가며 [favoriteSaveFailed] 안내를 보여 준다. iOS `ExerciseDetailView`와 같다.
 */
@Composable
fun ExerciseDetailScreen(
    exercise: Exercise,
    isFavorite: Boolean,
    onFavoriteChange: (Boolean) -> Unit,
    onBack: () -> Unit,
    onStart: () -> Unit,
    modifier: Modifier = Modifier,
    favoriteSaveFailed: Boolean = false,
) {
    Column(modifier.fillMaxSize().background(Color.White).statusBarsPadding().navigationBarsPadding()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 4.dp),
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "뒤로", tint = DfColor.Ink)
            }
            Spacer(Modifier.weight(1f))
            IconButton(
                onClick = { onFavoriteChange(!isFavorite) },
                modifier = Modifier.semantics {
                    contentDescription = if (isFavorite) "즐겨찾기에서 빼기" else "즐겨찾기에 넣기"
                },
            ) {
                Icon(
                    if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = null,
                    tint = DfColor.Ink,
                )
            }
        }
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
        ) {
            Figure(exercise)
            Text(
                exercise.title,
                color = DfColor.Ink,
                fontSize = 26.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.6).sp,
                modifier = Modifier.padding(top = 20.dp).semantics { heading() },
            )
            ExerciseChips(exercise, Modifier.padding(top = 10.dp))
            if (favoriteSaveFailed) {
                Text(
                    "즐겨찾기를 저장하지 못했어요. 다시 눌러 주세요.",
                    color = Color(0xFFB42318),
                    fontSize = 13.sp,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            ExerciseInstructions(exercise, Modifier.padding(top = 22.dp))
        }
        InkButton(onClick = onStart, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 8.dp)) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null)
            Text("이 동작 하기", fontSize = 17.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/** 영상이 있으면 영상, 없으면 어두운 카드에 동작 그림. */
@Composable
private fun Figure(exercise: Exercise) {
    val url = exercise.videoUrl
    if (url != null) {
        ExerciseVideo(url, Modifier.clip(DfShape.Hero))
        return
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .padding(top = 8.dp)
            .fillMaxWidth()
            .height(240.dp)
            .background(DfBrush.darkCard, DfShape.Hero),
    ) {
        Pictogram(exercise.id, 170.dp, color = Color(0xFFE8EDF7), lineWidth = 2.4f)
        Text(
            "영상 준비 중",
            color = DfColor.OnNavyMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(14.dp)
                .background(Color.White.copy(alpha = 0.1f), DfShape.Pill)
                .padding(horizontal = 9.dp, vertical = 4.dp),
        )
    }
}
