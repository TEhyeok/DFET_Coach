package kr.co.dfet.coach.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kr.co.dfet.coach.domain.SlotStatus

/** 1차 와이어프레임의 색. iOS `DesignSystem/Theme.swift`와 같은 값이다. 디자인 방향이 정해지면 이 파일만 바꾼다. */
object DfColor {
    val Navy = Color(0xFF1F2A5A)
    val NavySoft = Color(0xFF3A4577)
    val OnNavyMuted = Color(0xFFD5DAEA)
    val Background = Color(0xFFF4F5F7)
    val Surface = Color.White
    val Text = Color(0xFF1F2328)
    val TextSecondary = Color(0xFF5B6270)
    val Border = Color(0xFFD0D4DB)
    val Divider = Color(0xFFE4E7EC)
    val ChipMuted = Color(0xFFE4E7EC)
    val ChipMutedText = Color(0xFF4A5160)
}

object DfShape {
    val Card = RoundedCornerShape(16.dp)
    val Hero = RoundedCornerShape(20.dp)
    val Button = RoundedCornerShape(14.dp)
}

@Composable
fun DfetTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = DfColor.Navy,
            onPrimary = Color.White,
            background = DfColor.Background,
            surface = DfColor.Surface,
            onSurface = DfColor.Text,
            onSurfaceVariant = DfColor.TextSecondary,
            outline = DfColor.Border,
            secondaryContainer = DfColor.ChipMuted,
        ),
    ) {
        Surface(color = DfColor.Background, content = content)
    }
}

/** 흰 바탕 + 테두리 카드. */
@Composable
fun DfCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .border(BorderStroke(1.dp, DfColor.Border), DfShape.Card)
            .background(DfColor.Surface, DfShape.Card)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        content = content,
    )
}

/** 상태 칩(완료·지금·예정). */
@Composable
fun StatusChip(status: SlotStatus) {
    val chip = RoundedCornerShape(999.dp)
    val (fg, bg) = when (status) {
        SlotStatus.DONE -> Color.White to DfColor.Navy
        SlotStatus.NOW -> DfColor.Navy to Color.Transparent
        SlotStatus.UPCOMING, SlotStatus.MISSED -> DfColor.ChipMutedText to DfColor.ChipMuted
    }
    var modifier = Modifier.background(bg, chip)
    if (status == SlotStatus.NOW) modifier = modifier.border(1.5.dp, DfColor.Navy, chip)
    Text(
        text = status.label,
        color = fg,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier.padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

/** 정보 칩(부위·준비물·표시). [strong]은 난이도처럼 강조할 때. */
@Composable
fun InfoChip(text: String, strong: Boolean = false) {
    Text(
        text = text,
        color = if (strong) Color.White else DfColor.ChipMutedText,
        fontSize = 12.sp,
        fontWeight = if (strong) FontWeight.SemiBold else FontWeight.Normal,
        modifier = Modifier
            .background(if (strong) DfColor.Navy else DfColor.ChipMuted, RoundedCornerShape(999.dp))
            .padding(horizontal = 10.dp, vertical = 3.dp),
    )
}
