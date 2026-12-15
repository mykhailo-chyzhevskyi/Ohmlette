package ua.chyzhevskyi.ohmlette

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

@Composable fun BenchBackground(scrollOffset:()->Float={0f}) {
    Canvas(Modifier.fillMaxSize()) {
        drawRect(Color(0xFF0B0E13))
        // One physical pixel-aligned step on BOTH axes; never stretch to fill.
        val step=kotlin.math.round(24.dp.toPx()).coerceAtLeast(1f)
        val offset=scrollOffset()
        var x=0f;var col=0
        while(x<size.width) {drawLine(Color.White.copy(alpha=if(col%5==0) .025f else .012f),Offset(x,0f),Offset(x,size.height),1f);x+=step;col++}
        var y=-(offset%step);var row=kotlin.math.floor(offset/step).toInt()
        while(y<size.height) {drawLine(Color.White.copy(alpha=if(row%5==0) .025f else .012f),Offset(0f,y),Offset(size.width,y),1f);y+=step;row++}
    }
}

fun Modifier.benchPanel(accent:Boolean=false):Modifier {
    val shape=RoundedCornerShape(14.dp)
    return background(Brush.linearGradient(listOf(if(accent) Color(0x242F2913) else Color(0xE61A2029),Color(0xCD10151D))),shape)
        .drawWithCache {
            val glow=Brush.radialGradient(listOf(Color(0xFFFFD33D).copy(alpha=if(accent) .065f else .018f),Color.Transparent),
                center=Offset(size.width*.12f,0f),radius=kotlin.math.max(size.width*.7f,1f))
            onDrawBehind {drawRoundRect(glow,cornerRadius=androidx.compose.ui.geometry.CornerRadius(14.dp.toPx()))}
        }
        .border(1.dp,if(accent) Color(0x50FFD33D) else Color(0xFF303741),shape)
}

@Composable fun BenchHeading() {
    Box(Modifier.fillMaxWidth().benchPanel(true).clip(RoundedCornerShape(14.dp))) {
    Canvas(Modifier.matchParentSize()) {
        drawRect(Brush.radialGradient(listOf(Color(0x24FFD33D),Color.Transparent),center=Offset(27.dp.toPx(),27.dp.toPx()),radius=180.dp.toPx()))
    }
    Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            Canvas(Modifier.size(14.dp)) {
                drawCircle(Brush.radialGradient(listOf(Color(0x80FFD33D),Color.Transparent)),radius=size.width/2)
                drawCircle(Color(0xFFFFD33D),radius=size.width*.2f)
            }
            Text("OHMLETTE / РОБОЧИЙ СТІЛ",fontFamily=FontFamily.Monospace,style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.primary)
        }
        Text("Знайдіть потрібний інструмент",style=MaterialTheme.typography.titleMedium)

    }
    }
}
