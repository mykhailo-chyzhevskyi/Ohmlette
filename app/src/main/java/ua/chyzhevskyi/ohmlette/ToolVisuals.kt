package ua.chyzhevskyi.ohmlette

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import kotlin.math.*

@Composable fun CircuitPreview(kind:String,parallel:Boolean=false,count:Int=2) {
    val yellow=MaterialTheme.colorScheme.primary
    Canvas(Modifier.fillMaxWidth().height(if(kind=="rc") 150.dp else 110.dp)) {
        scale(size.width/320f,size.height/150f,pivot=Offset.Zero) {
            fun wire(x:Float,y:Float,a:Float,b:Float)=drawLine(yellow,Offset(x,y),Offset(a,b),2.2f,StrokeCap.Round)
            fun cap(x:Float,y:Float) {wire(x-20,y,x-4,y);wire(x-4,y-13,x-4,y+13);wire(x+4,y-13,x+4,y+13);wire(x+4,y,x+20,y)}
            if(kind=="rc") {
                wire(35f,50f,90f,50f);drawRect(yellow,Offset(90f,38f),Size(70f,24f),style=Stroke(2.2f));wire(160f,50f,250f,50f)
                wire(250f,50f,250f,78f);wire(232f,78f,268f,78f);wire(232f,87f,268f,87f);wire(250f,87f,250f,120f);wire(250f,120f,35f,120f);wire(35f,120f,35f,99f)
                drawCircle(yellow,24f,Offset(35f,75f),style=Stroke(2.2f));wire(35f,51f,35f,50f)
                wire(27f,69f,43f,69f);wire(35f,63f,35f,75f);wire(29f,83f,41f,83f)
                drawCircle(yellow,3f,Offset(250f,50f));wire(250f,50f,295f,50f)
                val paint=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {color=android.graphics.Color.LTGRAY;textSize=14f}
                drawContext.canvas.nativeCanvas.drawText("R",119f,26f,paint);drawContext.canvas.nativeCanvas.drawText("C",280f,87f,paint)
            } else if(parallel) {
                wire(55f,25f,55f,125f);wire(265f,25f,265f,125f)
                val n=count.coerceIn(1,4)
                for(i in 0 until n) {val y=if(n==1) 75f else 25f+i*100f/(n-1);wire(55f,y,140f,y);cap(160f,y);wire(180f,y,265f,y)}
                wire(15f,75f,55f,75f);wire(265f,75f,305f,75f)
                drawCircle(yellow,3f,Offset(55f,75f));drawCircle(yellow,3f,Offset(265f,75f))
            } else {
                val n=count.coerceIn(1,4);var previous=15f
                for(i in 0 until n) {val x=if(n==1) 160f else 65f+i*190f/(n-1);wire(previous,75f,x-20f,75f);cap(x,75f);previous=x+20f}
                wire(previous,75f,305f,75f)
            }
        }
    }
}

@Composable fun ScopePreview(frequency:Double,delay:Double,rc:Boolean=false,discharge:Boolean=false,elapsed:Double=0.0) {
    val yellow=MaterialTheme.colorScheme.primary
    val cyan=Color(0xFF8CA9EC)
    var timeDiv by rememberSaveable {mutableStateOf(0.0001)}
    val valid=frequency.isFinite() && frequency>0 && delay.isFinite() && delay>=0 && elapsed.isFinite() && elapsed>=0 && (rc || (frequency*delay).isFinite())
    val visible=valid && (rc || frequency*timeDiv*10 in 0.02..40.0)
    Card(Modifier.fillMaxWidth().benchPanel(),colors=CardDefaults.cardColors(containerColor=Color.Transparent)) {
        Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text(if(rc) "Vс / час · ${if(discharge) "розряд" else "заряд"}" else "CH1 · сигнал    CH2 · із затримкою",style=MaterialTheme.typography.labelMedium)
            if(!rc) TouchPicker("Час на поділку",listOf(1e-9,1e-8,1e-7,1e-6,1e-5,1e-4,1e-3,1e-2,0.1,1.0).map {Engineering.display(it,"с") to "на поділку"},Engineering.display(timeDiv,"с"),{chosen->timeDiv=listOf(1e-9,1e-8,1e-7,1e-6,1e-5,1e-4,1e-3,1e-2,0.1,1.0).first {Engineering.display(it,"с")==chosen}},Modifier.fillMaxWidth())
            Canvas(Modifier.fillMaxWidth().height(150.dp)) {
                val w=size.width;val h=size.height
                for(i in 0..10) drawLine(Color.White.copy(alpha=.07f),Offset(w*i/10,0f),Offset(w*i/10,h),1f)
                for(i in 0..6) drawLine(Color.White.copy(alpha=.07f),Offset(0f,h*i/6),Offset(w,h*i/6),1f)
                if(visible) {
                    fun curve(shift:Double,color:Color) {
                        val path=Path()
                        for(i in 0..400) {
                            val x=i/400.0
                            val value=if(rc) {val e=exp(-x*5);if(discharge) e else 1-e} else .5+.34*sin(2*PI*(x*10*timeDiv*frequency-shift))
                            val y=if(rc) (h*(.9-.8*value)).toFloat() else (h*(1-value)).toFloat()
                            if(i==0) path.moveTo(0f,y) else path.lineTo((x*w).toFloat(),y)
                        }
                        drawPath(path,color,style=Stroke(2.dp.toPx(),cap=StrokeCap.Round))
                    }
                    curve(0.0,yellow)
                    if(!rc) curve((frequency*delay)%1.0,cyan)
                    else {
                        val x=(elapsed*frequency/5).coerceIn(0.0,1.0).toFloat()*w
                        drawLine(cyan,Offset(x,0f),Offset(x,h),2f)
                    }
                }
            }
            Text(if(!valid) "Введіть коректні значення для графіка" else if(!visible) "Змініть час на поділку, щоб побачити сигнал" else if(rc) "0 → 5τ · маркер — заданий час" else "${Engineering.display(timeDiv,"с")} / поділку · T = ${Engineering.display(1/frequency,"с")}",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
