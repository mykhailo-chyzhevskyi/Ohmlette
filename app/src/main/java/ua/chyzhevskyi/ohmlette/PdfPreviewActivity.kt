package ua.chyzhevskyi.ohmlette

import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.graphics.pdf.PdfRenderer
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import android.os.Handler
import android.os.Looper

class PdfPreviewActivity:ComponentActivity() {
    private val worker=Executors.newSingleThreadExecutor()
    private val main=Handler(Looper.getMainLooper())
    private var renderer:PdfRenderer?=null
    private var descriptor:ParcelFileDescriptor?=null
    private var bitmap by mutableStateOf<Bitmap?>(null)
    private var page by mutableStateOf(0)
    private var count by mutableStateOf(0)
    private var error by mutableStateOf<String?>(null)
    private var busy by mutableStateOf(false)
    private var alive=true
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {MaterialTheme(colorScheme=darkColorScheme(primary=Color(0xFFFFD33D))) {
            Surface(Modifier.fillMaxSize()) {Column(Modifier.statusBarsPadding().navigationBarsPadding().padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                    TextButton(onClick={finish()}) {Text("До картки")}
                    Text("PDF · ${if(count>0) page+1 else 0} / $count")
                }
                if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                error?.let {Text(it,color=MaterialTheme.colorScheme.error)}
                bitmap?.let {
                    var zoom by remember(page) {mutableStateOf(1f)}
                    var pan by remember(page) {mutableStateOf(Offset.Zero)}
                    Box(Modifier.fillMaxWidth().weight(1f).clipToBounds().pointerInput(page) {
                        detectTransformGestures {_,delta,scale,_->zoom=(zoom*scale).coerceIn(1f,5f);pan=if(zoom==1f) Offset.Zero else pan+delta}
                    }) {Image(it.asImageBitmap(),"Сторінка ${page+1}",Modifier.fillMaxSize().graphicsLayer {scaleX=zoom;scaleY=zoom;translationX=pan.x;translationY=pan.y})}
                    if(zoom>1f) TextButton(onClick={zoom=1f;pan=Offset.Zero}) {Text("Скинути масштаб")}
                }
                val quote=intent.getStringExtra("quote").orEmpty()
                if(quote.isNotBlank()) {
                    var expanded by remember {mutableStateOf(false)}
                    TextButton(onClick={expanded=!expanded}) {Text(if(expanded) "Згорнути цитату" else "Цитата для звірки")}
                    if(expanded) Text(quote,Modifier.heightIn(max=160.dp).verticalScroll(rememberScrollState()),style=MaterialTheme.typography.bodySmall)
                }
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                    OutlinedButton(onClick={render(page-1)},enabled=!busy && page>0) {Text("Попередня")}
                    OutlinedButton(onClick={render(page+1)},enabled=!busy && page+1<count) {Text("Наступна")}
                }
            }}
        }}
        busy=true
        worker.execute {
            try {
                val doc=intent.getStringExtra("documentId")?:error("Немає документа")
                require(doc.matches(Regex("[a-f0-9]{64}")))
                val file=File(filesDir,"pdf/$doc.pdf")
                if(!file.exists()) {
                    val base=getSharedPreferences("backend",MODE_PRIVATE).getString("url","http://10.0.2.2:8000")!!.trimEnd('/')
                    val connection=URL("$base/documents/$doc.pdf").openConnection() as HttpURLConnection
                    try {
                        connection.connectTimeout=10000;connection.readTimeout=30000
                        require(connection.responseCode==200) {"PDF відсутній на сервері"}
                        file.parentFile!!.mkdirs();val temp=File(file.parentFile,"$doc.tmp")
                        try {
                            connection.inputStream.use {input->temp.outputStream().use {out->
                                val buffer=ByteArray(8192);var total=0
                                while(true) {val n=input.read(buffer);if(n<0)break;total+=n;require(total<=15*1024*1024);out.write(buffer,0,n)}
                            }}
                            check(temp.renameTo(file))
                        } finally {temp.delete()}
                    } finally {connection.disconnect()}
                }
                descriptor=ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY)
                renderer=PdfRenderer(descriptor!!)
                val total=renderer!!.pageCount
                main.post {if(alive) {count=total;render((intent.getIntExtra("page",1)-1).coerceIn(0,total-1))}}
            } catch(e:Exception) {main.post {if(alive) {busy=false;error=e.message?:"Не вдалося відкрити PDF"}}}
        }
    }
    private fun render(number:Int) {
        busy=true
        worker.execute {try {
            val image=renderer!!.openPage(number).use {p->
                val width=1400;val height=(width.toFloat()*p.height/p.width).toInt().coerceAtMost(5000)
                Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888).also {it.eraseColor(android.graphics.Color.WHITE);p.render(it,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)}
            }
            main.post {if(alive) {bitmap=image;page=number;busy=false}}
        } catch(e:Exception) {main.post {if(alive) {busy=false;error="Не вдалося показати сторінку"}}}}
    }
    override fun onDestroy() {alive=false;worker.execute {renderer?.close();descriptor?.close()};worker.shutdown();super.onDestroy()}
}
