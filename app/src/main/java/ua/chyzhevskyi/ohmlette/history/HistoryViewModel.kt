package ua.chyzhevskyi.ohmlette.history

import android.app.Application
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import org.json.JSONObject
import java.util.concurrent.Executors

class HistoryViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = HistoryRepository(HistoryDao(application))
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private var active = true
    var records by mutableStateOf<List<HistoryRecord>>(emptyList()); private set
    var selected by mutableStateOf<HistoryRecord?>(null); private set
    var loading by mutableStateOf(false); private set
    var error by mutableStateOf<String?>(null); private set

    data class PadJob(val busy:Boolean=false,val error:String?=null,val result:String?=null)
    var padJobs by mutableStateOf<Map<String,PadJob>>(emptyMap());private set
    private val padWorker=Executors.newSingleThreadExecutor()

    fun generatePads(id:String,documentId:String,partNumber:String) {
        if(padJobs[id]?.busy==true) return
        val context=getApplication<Application>()
        if(context.getSharedPreferences("pad-corrections",0).contains(id)) return
        val previous=context.getSharedPreferences("pad-generated",0).getString(id,null)
        padJobs=padJobs+(id to PadJob(busy=true,result=previous))
        padWorker.execute {
            val result=runCatching {
                val endpoint=context.getSharedPreferences("backend",0).getString("url","http://127.0.0.1:8000")!!.trimEnd('/')
                FootprintClient.generate(endpoint,documentId,partNumber)
            }
            // Network jobs survive Activity recreation. Store before notifying UI.
            result.onSuccess {json->context.getSharedPreferences("pad-generated",0).edit().putString(id,json).commit()}
            main.post {
                if(active) {
                    padJobs=padJobs+(id to result.fold({PadJob(result=it)},{PadJob(result=previous,error=if(it is java.io.IOException) "Немає зв’язку з backend. Перевірте підключення та повторіть." else it.message?:"Не вдалося створити пади")}))
                    if(result.isSuccess) worker.execute {
                        repository.setReviewed(id,false)
                        val updated=repository.get(id);val list=repository.list()
                        main.post {if(active) {records=list;if(selected?.id==id) selected=updated}}
                    }
                }
            }
        }
    }

    fun load() = execute { Update(records = repository.list()) }
    fun open(id: String) {
        selected=null
        execute {Update(selected = repository.get(id) ?: error("Запис більше не існує"), updateSelection = true)}
    }
    fun closeDetails() { selected = null }
    fun delete(id: String) = execute {
        repository.delete(id)
        Update(records = repository.list(), updateSelection = true)
    }
    fun setReviewed(id: String, reviewed: Boolean) = execute {
        repository.setReviewed(id,reviewed)
        Update(records=repository.list(),selected=repository.get(id),updateSelection=true)
    }

    // Called from the network worker after a complete, successful response.
    // Persistence completes even if the screen leaves composition meanwhile.
    @Synchronized fun recordSuccess(part: String, isFile: Boolean, source: String, card: JSONObject): String {
        return repository.add(part, isFile, source, card).id
    }

    private fun execute(operation: () -> Update) {
        loading = true; error = null
        worker.execute {
            val outcome = runCatching { operation() }
            main.post {
                if(active) {
                    loading = false
                    outcome.onSuccess { update ->
                        update.records?.let { records = it }
                        if(update.updateSelection) selected = update.selected
                    }.onFailure { error = it.message ?: "Не вдалося прочитати історію" }
                }
            }
        }
    }

    private data class Update(val records: List<HistoryRecord>? = null, val selected: HistoryRecord? = null, val updateSelection: Boolean = false)
    override fun onCleared() {
        active = false
        worker.execute { repository.close() }
        worker.shutdown()
        padWorker.shutdown()
    }
}
