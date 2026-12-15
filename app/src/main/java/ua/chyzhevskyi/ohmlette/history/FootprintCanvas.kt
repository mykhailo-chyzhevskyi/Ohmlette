package ua.chyzhevskyi.ohmlette.history

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import java.util.Locale
import kotlin.math.*

private fun mm(n:Double)=String.format(Locale.US,"%.3f",n).trimEnd('0').trimEnd('.')

@OptIn(ExperimentalLayoutApi::class)
@Composable fun FootprintCanvas(pads:List<CopperPad>,selected:Int,onEditSelected:(()->Unit)?=null,onSelected:(Int)->Unit) {
    var zoom by rememberSaveable(pads) {mutableFloatStateOf(1f)}
    var pan by remember(pads) {mutableStateOf(Offset.Zero)}
    var dimensions by rememberSaveable {mutableStateOf(true)}
    var measureMode by rememberSaveable {mutableStateOf("Габарит")}
    var reference by rememberSaveable(pads,selected) {mutableIntStateOf((selected+1)%pads.size)}
    val bounds=remember(pads) {FootprintGeometry.bounds(pads)}
    val yellow=MaterialTheme.colorScheme.primary
    val blue=Color(0xFF8DAEC8)
    var viewport by remember {mutableStateOf(IntSize.Zero)}
    val transform=rememberTransformableState {centroid,factor,delta,_->
        val next=(zoom*factor).coerceIn(1f,8f)
        val centre=Offset(viewport.width/2f,viewport.height/2f)
        val anchor=if(centroid.x.isFinite() && centroid.y.isFinite()) centroid-centre else Offset.Zero
        val offset=(pan-anchor)*(next/zoom)+anchor+delta
        zoom=next
        pan=if(zoom<=1f) Offset.Zero else Offset(offset.x.coerceIn(-viewport.width*zoom/2,viewport.width*zoom/2),offset.y.coerceIn(-viewport.height*zoom/2,viewport.height*zoom/2))
    }
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick={zoom=(zoom/1.5f).coerceAtLeast(1f);if(zoom==1f) pan=Offset.Zero},enabled=zoom>1f,modifier=Modifier.semantics {contentDescription="Зменшити креслення"}.sizeIn(minWidth=52.dp,minHeight=48.dp),contentPadding=PaddingValues(8.dp)) {Text("−",style=MaterialTheme.typography.titleLarge)}
        OutlinedButton(onClick={zoom=(zoom*1.5f).coerceAtMost(8f)},enabled=zoom<8f,modifier=Modifier.semantics {contentDescription="Збільшити креслення"}.sizeIn(minWidth=52.dp,minHeight=48.dp),contentPadding=PaddingValues(8.dp)) {Text("+",style=MaterialTheme.typography.titleLarge)}
        OutlinedButton(onClick={zoom=1f;pan=Offset.Zero},modifier=Modifier.weight(1f).heightIn(min=48.dp),contentPadding=PaddingValues(8.dp)) {Text("Усі пади · ${mm(zoom.toDouble())}×")}
    }
    FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        FilterChip(selected=dimensions,onClick={dimensions=!dimensions},label={Text("Розміри")},modifier=Modifier.heightIn(min=48.dp))
        if(dimensions) listOf("Габарит","Пад","Крок").filter {it!="Крок" || pads.size>1}.forEach {mode->
            FilterChip(selected=measureMode==mode,onClick={measureMode=mode},label={Text(mode)},modifier=Modifier.heightIn(min=48.dp))
        }
    }
    val chosen=pads[selected.coerceIn(pads.indices)]
    if(dimensions && measureMode=="Пад" && onEditSelected!=null) TextButton(onClick=onEditSelected,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) {
        Text("Пад ${chosen.number} · ${mm(chosen.width)} × ${mm(chosen.height)} мм · змінити розміри")
    }
    Canvas(Modifier.fillMaxWidth().height(330.dp).semantics {contentDescription="Футпрінт, вигляд зверху, ${pads.size} падів. Вибрано пад ${chosen.number}: центр X ${mm(chosen.x)}, Y ${mm(chosen.y)} мм. Вибір пада також доступний під кресленням."}.onSizeChanged {viewport=it}.clip(RoundedCornerShape(16.dp)).background(Color(0xFF0C1119))
        .pointerInput(pads,zoom,pan) {
            detectTapGestures(onDoubleTap={zoom=1f;pan=Offset.Zero},onTap={tap->
                val margin=48.dp.toPx()
                val scale=min((size.width-2*margin)/bounds.width.coerceAtLeast(.1),(size.height-2*margin)/bounds.height.coerceAtLeast(.1))*zoom
                val x=(tap.x-size.width/2-pan.x)/scale+bounds.centreX
                val y=-(tap.y-size.height/2-pan.y)/scale+bounds.centreY
                FootprintGeometry.hit(pads,x,y,10.dp.toPx()/scale)?.let(onSelected)
            })
        }.transformable(transform,canPan={zoom>1f})) {
        clipRect {
            val margin=48.dp.toPx()
            val scale=min((size.width-2*margin)/bounds.width.coerceAtLeast(.1),(size.height-2*margin)/bounds.height.coerceAtLeast(.1))*zoom
            fun at(x:Double,y:Double)=Offset((size.width/2+pan.x+(x-bounds.centreX)*scale).toFloat(),(size.height/2+pan.y-(y-bounds.centreY)*scale).toFloat())
            fun text(label:String,pos:Offset,color:Color=blue) {
                val paint=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    this.color=android.graphics.Color.rgb((color.red*255).toInt(),(color.green*255).toInt(),(color.blue*255).toInt())
                    textSize=11.dp.toPx();textAlign=android.graphics.Paint.Align.CENTER
                }
                val width=paint.measureText(label)
                drawRoundRect(Color(0xFF0C1119),pos-Offset(width/2+4.dp.toPx(),paint.textSize),Size(width+8.dp.toPx(),paint.textSize+5.dp.toPx()),androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()))
                drawContext.canvas.nativeCanvas.drawText(label,pos.x,pos.y,paint)
            }
            // Physical grid, bounded iteration regardless of zoom or coordinates.
            val step=10.0.pow(floor(log10((bounds.width.coerceAtLeast(bounds.height)/6).coerceAtLeast(.001))))
            val left=bounds.centreX+(-size.width/2-pan.x)/scale
            val bottom=bounds.centreY-((size.height/2-pan.y)/scale)
            val gridStep=if(step*scale<12.dp.toPx()) step*5 else step
            for(i in 0..80) {
                val x=floor(left/gridStep)*gridStep+i*gridStep
                val y=floor(bottom/gridStep)*gridStep+i*gridStep
                drawLine(Color.White.copy(alpha=.055f),at(x,bottom),at(x,bottom+size.height/scale),1f)
                drawLine(Color.White.copy(alpha=.055f),at(left,y),at(left+size.width/scale,y),1f)
            }
            val origin=at(0.0,0.0)
            drawLine(blue.copy(alpha=.25f),Offset(0f,origin.y),Offset(size.width,origin.y))
            drawLine(blue.copy(alpha=.25f),Offset(origin.x,0f),Offset(origin.x,size.height))
            drawCircle(blue,4.dp.toPx(),origin,style=Stroke(1.dp.toPx()))
            pads.forEachIndexed {i,p->
                val centre=at(p.x,p.y);val w=(p.width*scale).toFloat();val h=(p.height*scale).toFloat()
                val color=if(i==selected) yellow else Color(0xFFC68C61)
                rotate(-p.rotation.toFloat(),centre) {
                    if(p.shape=="rect") drawRect(color,centre-Offset(w/2,h/2),Size(w,h))
                    else drawRoundRect(color,centre-Offset(w/2,h/2),Size(w,h),androidx.compose.ui.geometry.CornerRadius(min(w,h)/2))
                    if(p.drill>0) drawCircle(Color(0xFF0C1119),(p.drill*scale/2).toFloat(),centre)
                }
                val paint=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {this.color=android.graphics.Color.BLACK;textSize=13.dp.toPx();textAlign=android.graphics.Paint.Align.CENTER;isFakeBoldText=true}
                drawContext.canvas.nativeCanvas.drawText(p.number,centre.x,centre.y+paint.textSize/3,paint)
                if(p.number=="1") {
                    val box=FootprintGeometry.bounds(listOf(p));val tip=at(box.left,box.top)-Offset(5.dp.toPx(),5.dp.toPx())
                    val marker=Path().apply {moveTo(tip.x,tip.y);lineTo(tip.x-10.dp.toPx(),tip.y);lineTo(tip.x,tip.y-10.dp.toPx());close()}
                    drawPath(marker,yellow)
                }
            }
            if(dimensions) {
                fun dim(a:Offset,b:Offset,label:String,color:Color) {
                    drawLine(color,a,b,1.dp.toPx())
                    val v=b-a;val length=v.getDistance().coerceAtLeast(1f);val normal=Offset(-v.y/length,v.x/length)*4.dp.toPx()
                    drawLine(color,a-normal,a+normal,1.dp.toPx());drawLine(color,b-normal,b+normal,1.dp.toPx())
                    text(label,(a+b)/2f-Offset(0f,5.dp.toPx()),color)
                }
                if(measureMode=="Габарит") {
                    val tl=at(bounds.left,bounds.top);val tr=at(bounds.right,bounds.top);val br=at(bounds.right,bounds.bottom)
                    val up=Offset(0f,-24.dp.toPx());val right=Offset(28.dp.toPx(),0f)
                    drawLine(blue.copy(alpha=.5f),tl,tl+up);drawLine(blue.copy(alpha=.5f),tr,tr+up)
                    dim(tl+up,tr+up,"${mm(bounds.width)} мм",blue)
                    drawLine(blue.copy(alpha=.5f),tr,tr+right);drawLine(blue.copy(alpha=.5f),br,br+right)
                    dim(tr+right,br+right,"${mm(bounds.height)} мм",blue)
                } else if(measureMode=="Крок" && pads.size>1) {
                    val a=pads[selected.coerceIn(pads.indices)];val b=pads[reference.coerceIn(pads.indices)]
                    dim(at(a.x,a.y),at(b.x,b.y),"${mm(hypot(a.x-b.x,a.y-b.y))} мм",blue)
                } else {
                    val p=pads[selected.coerceIn(pads.indices)];val t=Math.toRadians(p.rotation)
                    fun local(x:Double,y:Double)=at(p.x+x*cos(t)-y*sin(t),p.y+x*sin(t)+y*cos(t))
                    val offset=18.dp.toPx()/scale
                    dim(local(-p.width/2,-p.height/2-offset),local(p.width/2,-p.height/2-offset),"W ${mm(p.width)} мм",yellow)
                    dim(local(p.width/2+offset,-p.height/2),local(p.width/2+offset,p.height/2),"H ${mm(p.height)} мм",yellow)
                }
            }
        }
    }
    if(dimensions && measureMode=="Крок" && pads.size>1) {
        val a=pads[selected.coerceIn(pads.indices)];val b=pads[reference.coerceIn(pads.indices)]
        OutlinedButton(onClick={reference=(reference+1)%pads.size;if(reference==selected) reference=(reference+1)%pads.size},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) {Text("Пад ${a.number} ↔ ${b.number} · змінити другий")}
        Text("Між центрами: ΔX ${mm(abs(a.x-b.x))} · ΔY ${mm(abs(a.y-b.y))} мм",style=MaterialTheme.typography.bodySmall)
        if(abs(a.rotation%180)<1e-6 && abs(b.rotation%180)<1e-6) {
            if(abs(a.y-b.y)<1e-6) Text("Зазор між краями по X: ${mm(abs(a.x-b.x)-(a.width+b.width)/2)} мм",style=MaterialTheme.typography.bodySmall)
            else if(abs(a.x-b.x)<1e-6) Text("Зазор між краями по Y: ${mm(abs(a.y-b.y)-(a.height+b.height)/2)} мм",style=MaterialTheme.typography.bodySmall)
        }
    }
    Text("Два пальці — масштаб · після збільшення тягніть креслення · подвійний дотик — усі пади. Жовтий трикутник — пад 1.",style=MaterialTheme.typography.bodySmall)
}
