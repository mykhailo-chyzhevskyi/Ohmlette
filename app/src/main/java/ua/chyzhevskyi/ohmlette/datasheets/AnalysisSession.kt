package ua.chyzhevskyi.ohmlette.datasheets

import androidx.compose.runtime.mutableStateOf
import java.net.URI
import java.util.concurrent.atomic.AtomicBoolean
import org.json.JSONObject

/** One in-process analysis survives leaving the screen; a process death cannot resume HTTP. */
internal object AnalysisSession {
    val gate=AnalysisGate()
    val busy=mutableStateOf(false)
    val error=mutableStateOf<String?>(null)
    val card=mutableStateOf<JSONObject?>(null)
    val savedId=mutableStateOf<String?>(null)
    val selectedParameters=mutableStateOf<Set<Int>>(emptySet())
    val selectedAttributes=mutableStateOf<Set<Int>>(emptySet())
    val saving=mutableStateOf(false)
    var request:AnalysisRequest?=null
    var draft:AnalysisRequest?=null
}
internal data class AnalysisRequest(val endpoint:String,val part:String,val link:String,val fileUri:String?,val fileName:String,val useLink:Boolean,val force:Boolean)

internal class AnalysisUiException(message:String):Exception(message)

/** Server details are classified, never rendered verbatim (they may include provider internals). */
internal fun analysisHttpMessage(code:Int,detail:String):String {
    val text=detail.lowercase(java.util.Locale.ROOT)
    return when {
        code==401 || code==403 -> "Сервер відхилив доступ. Перевірте адресу й налаштування сервера."
        code==404 -> "За цією адресою немає сервісу карток. Перевірте адресу сервера."
        code==429 || "quota" in text || "квот" in text || "resource_exhausted" in text -> "Ліміт сервісу аналізу вичерпано. Зачекайте й повторіть; документ і артикул збережені."
        code==503 -> "Сервіс AI зараз не може завершити аналіз. Перевірте налаштування провайдера на сервері або повторіть пізніше."
        code>=500 -> "На сервері сталася помилка. Повторіть пізніше; введені дані збережені."
        code==413 || "15 мі" in text || "15 м" in text -> "PDF завеликий. Оберіть файл до 15 МіБ."
        "парол" in text || "encrypted" in text -> "PDF захищений паролем. Оберіть незахищену копію."
        "текстового шару" in text || "ocr" in text -> "У PDF немає текстового шару. Оберіть текстовий даташит; розпізнавання сканів поки недоступне."
        "100 стор" in text -> "PDF містить забагато сторінок. Потрібен документ до 100 сторінок."
        "артикул" in text || "partnumber" in text -> "Перевірте точний артикул латиницею, включно із суфіксом (до 100 символів)."
        code==422 || "pdf" in text -> "Не вдалося завантажити або прочитати PDF. Спробуйте обрати збережений текстовий PDF-файл."
        else -> "Сервер не прийняв запит. Перевірте PDF, посилання та артикул."
    }
}

internal fun analysisErrorMessage(error:Throwable):String = when(error) {
    is AnalysisUiException -> error.message?:"Не вдалося завершити аналіз."
    is java.net.SocketTimeoutException -> "Сервер не відповів вчасно. Запит міг завершитися на сервері; перевірте картки перед повтором."
    is java.net.UnknownHostException, is java.net.ConnectException -> "Немає зв’язку із сервером. Перевірте мережу й адресу підключення."
    is SecurityException, is java.io.FileNotFoundException -> "Доступ до вибраного PDF втрачено. Оберіть файл повторно."
    is org.json.JSONException -> "Сервер повернув некоректну відповідь. Картку не збережено; спробуйте пізніше."
    is java.io.IOException -> "З’єднання перервано. Перевірте підключення й повторіть запит."
    else -> "Не вдалося створити або зберегти картку. Перевірте джерело й повторіть; введені дані збережені."
}

/** Atomic admission also rejects two clicks before recomposition or after navigation. */
internal class AnalysisGate {
    private val active=AtomicBoolean(false)
    fun tryStart():Boolean=active.compareAndSet(false,true)
    fun finish() {active.set(false)}
}

private fun validAnalysisHttp(value:String,server:Boolean)=runCatching {
        val uri=URI(value.trim())
        uri.scheme in listOf("http","https") && !uri.host.isNullOrBlank() && uri.userInfo==null &&
            (!server || (uri.query==null && uri.fragment==null)) && uri.port in -1..65535
    }.getOrDefault(false)

internal fun analysisEndpointIssue(endpoint:String):String? = if(validAnalysisHttp(endpoint,true)) null
    else "Вкажіть HTTP(S)-адресу сервера без логіна, пароля, параметрів і фрагмента."

internal fun analysisInputIssue(endpoint:String,part:String,useLink:Boolean,link:String,hasFile:Boolean):String? {
    return when {
        analysisEndpointIssue(endpoint)!=null -> analysisEndpointIssue(endpoint)
        part.isBlank() -> "Вкажіть точний артикул компонента."
        useLink && link.isBlank() -> "Додайте посилання на PDF."
        useLink && !validAnalysisHttp(link,false) -> "Посилання на PDF має бути повною HTTP(S)-адресою."
        !useLink && !hasFile -> "Оберіть PDF-файл на телефоні."
        else -> null
    }
}
