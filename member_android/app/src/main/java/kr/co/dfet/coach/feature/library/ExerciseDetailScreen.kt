package kr.co.dfet.coach.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kr.co.dfet.coach.domain.Exercise
import kr.co.dfet.coach.feature.exercise.ExerciseChips
import kr.co.dfet.coach.feature.exercise.ExerciseInstructions
import kr.co.dfet.coach.feature.exercise.ExerciseVideo
import kr.co.dfet.coach.ui.theme.DfColor
import kr.co.dfet.coach.ui.theme.DfShape

/** 회원 #6 운동 상세: 짧은 영상, 동작 설명, 난이도, 주의사항. */
@Composable
fun ExerciseDetailScreen(exercise: Exercise, onBack: () -> Unit, onStart: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().background(DfColor.Surface)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "뒤로", tint = DfColor.Text)
            }
            Text(exercise.title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = DfColor.Text)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            ExerciseVideo(exercise.videoUrl)
            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(exercise.title, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = DfColor.Text)
                    Text("${exercise.durationMinutes}분", fontSize = 14.sp, color = DfColor.TextSecondary)
                    ExerciseChips(exercise)
                }
                ExerciseInstructions(exercise)
            }
        }
        Button(
            onClick = onStart,
            shape = DfShape.Button,
            colors = ButtonDefaults.buttonColors(containerColor = DfColor.Navy),
            modifier = Modifier.fillMaxWidth().padding(20.dp).heightIn(min = 52.dp),
        ) { Text("이 운동 하기", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
    }
}
