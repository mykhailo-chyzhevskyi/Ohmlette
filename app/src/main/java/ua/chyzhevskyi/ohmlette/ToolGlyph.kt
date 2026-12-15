package ua.chyzhevskyi.ohmlette

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale

@Composable fun ToolGlyph(id:String,modifier:Modifier=Modifier,color:androidx.compose.ui.graphics.Color=MaterialTheme.colorScheme.primary) {
    Canvas(modifier) {
        scale(size.width/40,size.height/40,pivot=Offset.Zero) {
            fun line(x:Float,y:Float,a:Float,b:Float)=drawLine(color,Offset(x,y),Offset(a,b),2f,StrokeCap.Round)
            when(id) {
                "calculator"->{drawRect(color,Offset(7f,3f),Size(26f,34f),style=Stroke(2f));drawRect(color,Offset(11f,7f),Size(18f,7f),style=Stroke(1.5f));for(x in listOf(12f,20f,28f)) for(y in listOf(21f,29f)) drawCircle(color,1.7f,Offset(x,y))}
                "network"->{line(2f,20f,7f,20f);line(7f,10f,7f,30f);line(7f,10f,14f,10f);line(7f,30f,14f,30f);drawRect(color,Offset(14f,6f),Size(13f,8f),style=Stroke(2f));drawRect(color,Offset(14f,26f),Size(13f,8f),style=Stroke(2f));line(27f,10f,33f,10f);line(27f,30f,33f,30f);line(33f,10f,33f,30f);line(33f,20f,38f,20f)}
                "markings"->{drawRect(color,Offset(4f,10f),Size(32f,20f),style=Stroke(2f));for(x in listOf(12f,17f,27f)) line(x,10f,x,30f)}
                "ntc"->{line(2f,20f,10f,20f);drawRect(color,Offset(10f,13f),Size(20f,14f),style=Stroke(2f));line(30f,20f,38f,20f);line(11f,32f,29f,7f);line(27f,7f,34f,7f)}
                "wire"->{line(3f,9f,25f,9f);line(25f,9f,25f,28f);line(25f,28f,37f,28f);drawCircle(color,3f,Offset(3f,9f),style=Stroke(2f));drawCircle(color,3f,Offset(37f,28f),style=Stroke(2f));line(3f,18f,16f,18f);line(16f,18f,16f,36f)}
                "trace"->{drawPath(Path().apply {moveTo(4f,8f);lineTo(17f,8f);lineTo(25f,16f);lineTo(25f,32f);lineTo(36f,32f)},color,style=Stroke(5f));drawCircle(color,4f,Offset(4f,8f));drawCircle(color,4f,Offset(36f,32f))}
                "pads","manual-pads"->{for(x in listOf(5f,26f)) for(y in listOf(5f,17f,29f)) drawRect(color,Offset(x,y),Size(9f,7f));drawRect(color,Offset(17f,13f),Size(6f,15f),style=Stroke(1.5f))}
                "pad-centres"->{drawRect(color,Offset(3f,14f),Size(11f,17f),style=Stroke(2f));drawRect(color,Offset(26f,14f),Size(11f,17f),style=Stroke(2f));line(8f,10f,8f,35f);line(31f,10f,31f,35f);line(8f,6f,31f,6f);line(8f,6f,12f,3f);line(31f,6f,27f,3f);drawCircle(color,2f,Offset(8f,22f));drawCircle(color,2f,Offset(31f,22f))}
                "trace-width"->{drawRect(color,Offset(13f,3f),Size(14f,34f),style=Stroke(2f));line(3f,20f,37f,20f);line(3f,20f,8f,16f);line(3f,20f,8f,24f);line(37f,20f,32f,16f);line(37f,20f,32f,24f)}
                "awg"->{drawCircle(color,9f,Offset(20f,24f),style=Stroke(3f));line(6f,5f,34f,5f);line(8f,5f,8f,27f);line(32f,5f,32f,27f);line(8f,27f,12f,27f);line(28f,27f,32f,27f);line(20f,3f,20f,10f);line(25f,3f,25f,8f)}
                "shunt"->{drawRect(color,Offset(10f,14f),Size(20f,12f),style=Stroke(2f));line(2f,20f,10f,20f);line(30f,20f,38f,20f);line(13f,14f,13f,5f);line(27f,14f,27f,5f);drawCircle(color,2f,Offset(13f,4f),style=Stroke(1.5f));drawCircle(color,2f,Offset(27f,4f),style=Stroke(1.5f));line(16f,30f,24f,30f)}
                "ntc-table"->{drawRect(color,Offset(5f,4f),Size(30f,32f),style=Stroke(2f));line(5f,13f,35f,13f);line(16f,4f,16f,36f);line(5f,23f,35f,23f);line(5f,30f,35f,30f);drawPath(Path().apply {moveTo(21f,17f);lineTo(24f,20f);lineTo(30f,21f)},color,style=Stroke(2f))}
                "attenuator"->{line(2f,12f,38f,12f);drawRect(color,Offset(14f,8f),Size(12f,8f),style=Stroke(2f));line(8f,12f,8f,20f);line(32f,12f,32f,20f);for(x in listOf(8f,32f)){drawRect(color,Offset(x-3f,20f),Size(6f,10f),style=Stroke(2f));line(x,30f,x,35f);line(x-5f,35f,x+5f,35f)}}
                "link"->{for(x in listOf(7f,33f)){line(x,15f,x,35f);line(x-5f,8f,x,15f);line(x,15f,x+5f,8f);line(x-4f,35f,x+4f,35f)};line(12f,21f,28f,21f);line(28f,21f,24f,17f);line(12f,27f,28f,27f);line(12f,27f,16f,31f)}
                "lora"->{drawRect(color,Offset(3f,17f),Size(20f,18f),style=Stroke(2f));for(x in listOf(7f,12f,17f)) line(x,23f,x,29f);drawCircle(color,2f,Offset(27f,13f));drawArc(color,-90f,90f,false,Offset(19f,5f),Size(16f,16f),style=Stroke(2f));drawArc(color,-90f,90f,false,Offset(14f,0f),Size(26f,26f),style=Stroke(2f))}
                "reflection"->{line(3f,11f,36f,11f);line(36f,11f,30f,6f);line(36f,11f,30f,16f);line(36f,29f,10f,29f);line(10f,29f,16f,24f);line(10f,29f,16f,34f);line(37f,19f,37f,35f)}
                "db"->{for((x,h) in listOf(7f to 9f,17f to 18f,27f to 29f)) drawRect(color,Offset(x,35f-h),Size(6f,h),style=Stroke(2f));line(3f,37f,37f,37f)}
                "dbm"->{drawArc(color,180f,180f,false,Offset(4f,7f),Size(32f,32f),style=Stroke(2f));line(20f,23f,30f,12f);drawCircle(color,2.5f,Offset(20f,23f));line(6f,31f,34f,31f);line(10f,16f,13f,18f);line(20f,9f,20f,13f)}
                "twin-t"->{line(3f,32f,3f,7f);line(3f,32f,37f,32f);drawPath(Path().apply {moveTo(5f,9f);lineTo(13f,9f);cubicTo(17f,9f,17f,28f,21f,28f);cubicTo(25f,28f,25f,9f,29f,9f);lineTo(37f,9f)},color,style=Stroke(2f))}
                "rlc"->{line(3f,33f,3f,7f);line(3f,33f,37f,33f);drawPath(Path().apply {moveTo(5f,29f);cubicTo(18f,29f,16f,5f,21f,5f);cubicTo(26f,5f,24f,29f,37f,29f)},color,style=Stroke(2f));line(21f,27f,21f,37f)}
                "pwm-rc"->{drawPath(Path().apply {moveTo(3f,17f);lineTo(3f,5f);lineTo(12f,5f);lineTo(12f,17f);lineTo(21f,17f);lineTo(21f,5f);lineTo(30f,5f);lineTo(30f,17f);lineTo(37f,17f)},color,style=Stroke(2f));drawPath(Path().apply {moveTo(3f,34f);cubicTo(10f,23f,12f,23f,20f,29f);cubicTo(27f,34f,30f,24f,37f,26f)},color,style=Stroke(2f))}
                "waveform"->{drawPath(Path().apply {moveTo(3f,22f);cubicTo(10f,2f,13f,2f,20f,22f);cubicTo(27f,42f,30f,42f,37f,22f)},color,style=Stroke(2f));line(3f,13f,37f,13f);drawCircle(color,2f,Offset(30f,13f));line(4f,36f,12f,36f)}
                "filters"->{line(3f,31f,3f,7f);line(3f,31f,37f,31f);drawPath(Path().apply {moveTo(5f,10f);lineTo(20f,10f);lineTo(36f,27f)},color,style=Stroke(2f))}
                "antenna"->{line(20f,13f,20f,37f);line(9f,4f,20f,15f);line(20f,15f,31f,4f);drawCircle(color,2.5f,Offset(20f,17f));line(11f,37f,29f,37f)}
                "capacitor","caps"->{line(3f,20f,16f,20f);line(16f,8f,16f,32f);line(24f,8f,24f,32f);line(24f,20f,37f,20f)}
                "resistor","resistors"->{line(2f,20f,10f,20f);drawRect(color,Offset(10f,13f),Size(20f,14f),style=Stroke(2f));line(30f,20f,38f,20f);line(16f,13f,16f,27f);line(24f,13f,24f,27f)}
                "inductor"->{line(2f,24f,7f,24f);val p=Path().apply {moveTo(7f,24f);repeat(4) {i->val x=7f+i*6.5f;cubicTo(x-1f,7f,x+7.5f,7f,x+6.5f,24f)}};drawPath(p,color,style=Stroke(2f));line(33f,24f,38f,24f)}
                "mosfet"->{
                    // Generic insulated gate: no channel polarity or package is inferred.
                    line(3f,20f,14f,20f);line(14f,10f,14f,30f)
                    for(y in listOf(10f,18f,26f)) line(22f,y,22f,y+5f)
                    line(22f,10f,29f,10f);line(29f,10f,29f,4f);line(29f,4f,37f,4f)
                    line(22f,31f,29f,31f);line(29f,31f,29f,36f);line(29f,36f,37f,36f)
                    line(22f,20f,29f,20f);line(29f,20f,29f,31f)
                }
                "ic"->{
                    drawRect(color,Offset(9f,8f),Size(22f,24f),style=Stroke(2f))
                    for(y in listOf(12f,20f,28f)) {line(2f,y,9f,y);line(31f,y,38f,y)}
                    for(x in listOf(14f,26f)) {line(x,2f,x,8f);line(x,32f,x,38f)}
                    drawCircle(color,1.8f,Offset(14f,13f))
                    line(16f,20f,24f,20f);line(16f,25f,24f,25f)
                }
                "diode"->{line(2f,20f,11f,20f);drawPath(Path().apply {moveTo(11f,9f);lineTo(27f,20f);lineTo(11f,31f);close()},color,style=Stroke(2f));line(28f,9f,28f,31f);line(28f,20f,38f,20f)}
                "rc"->{line(4f,34f,4f,6f);line(4f,34f,37f,34f);drawPath(Path().apply {moveTo(5f,32f);cubicTo(10f,13f,18f,8f,36f,8f)},color,style=Stroke(2f))}
                "reactance"->{drawPath(Path().apply {moveTo(3f,20f);cubicTo(10f,-1f,13f,-1f,20f,20f);cubicTo(27f,41f,30f,41f,37f,20f)},color,style=Stroke(2f));line(3f,20f,37f,20f)}
                "energy"->{drawPath(Path().apply {moveTo(23f,3f);lineTo(9f,23f);lineTo(20f,23f);lineTo(16f,37f);lineTo(32f,16f);lineTo(22f,16f);close()},color,style=Stroke(2f))}
                "period"->{drawCircle(color,16f,Offset(20f,20f),style=Stroke(2f));line(20f,20f,20f,9f);line(20f,20f,29f,24f)}
                else->{line(5f,12f,35f,12f);line(5f,28f,35f,28f);line(29f,6f,35f,12f);line(35f,12f,29f,18f);line(11f,22f,5f,28f);line(5f,28f,11f,34f)}
            }
        }
    }
}
