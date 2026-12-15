package ua.chyzhevskyi.ohmlette.calculations.core

import com.notkamui.keval.Keval
import java.math.BigDecimal

/** Engineering literals around the MIT Keval parser. No executable scripting. */
object EngineeringExpression {
    private val number=Regex("(?:[0-9]+(?:[.,][0-9]*)?|[.,][0-9]+)(?:[eE][+-]?[0-9]+)?")
    private val embedded=Regex("([0-9]+)([RrpkKnumMGµμ])([0-9]+)")
    private val factors=mapOf('p' to 1e-12,'n' to 1e-9,'u' to 1e-6,'µ' to 1e-6,'μ' to 1e-6,'m' to 1e-3,'R' to 1.0,'r' to 1.0,'k' to 1e3,'K' to 1e3,'M' to 1e6,'G' to 1e9)
    private val functions=setOf("sqrt","cbrt","abs","sin","cos","tan","asin","acos","atan","ln","log10","log2","exp","min","max","floor","ceil","round")
    fun evaluate(text:String,ans:Double?=null):Double {
        require(text.isNotBlank() && text.length<=1024) {"Введіть вираз до 1024 символів"}
        var depth=0
        text.forEach {if(it=='(') {depth++;require(depth<=32) {"Забагато вкладених дужок"}};if(it==')') depth--}
        require(depth==0) {"Перевірте дужки"}
        val input=text.replace('×','*').replace('÷','/').replace('−','-').replace("π","PI")
        val out=StringBuilder();var at=0;var count=0
        while(at<input.length) {
            require(++count<=512) {"Вираз надто складний"}
            val c=input[at]
            if(c.isWhitespace()) {out.append(' ');at++;continue}
            if(c.isDigit() || c=='.' || c==',') {
                val e=embedded.find(input,at)?.takeIf {it.range.first==at && (it.range.last+1==input.length || !input[it.range.last+1].isLetterOrDigit())}
                if(e!=null) {
                    out.append('(').append(e.groupValues[1]).append('.').append(e.groupValues[3]).append('*').append(BigDecimal.valueOf(factors.getValue(e.groupValues[2][0])).toPlainString()).append(')')
                    at=e.range.last+1;continue
                }
                val m=number.find(input,at)?.takeIf {it.range.first==at}?:error("Некоректне число")
                val value=m.value.replace(',','.').toDouble()
                require(value.isFinite()) {"Число завелике"}
                at=m.range.last+1
                val suffix=input.getOrNull(at)
                val factor=if(suffix!=null && suffix in factors && (at+1==input.length || !input[at+1].isLetterOrDigit())) factors[suffix] else null
                val scaled=value*(factor?:1.0)
                require(scaled.isFinite()) {"Число завелике"}
                out.append('(').append(BigDecimal.valueOf(scaled).toPlainString()).append(')')
                if(factor!=null) at++
            } else if(c.isLetter() || c=='_') {
                var end=at+1;while(end<input.length && (input[end].isLetterOrDigit() || input[end]=='_')) end++
                val word=input.substring(at,end)
                out.append(when {word.equals("pi",true)->"PI";word=="e"->"e";word.equals("ans",true)->{require(ans!=null && ans.isFinite()) {"Ще немає попереднього результату"};"($ans)"};word.lowercase() in functions->word.lowercase();else->error("Невідома функція або константа: $word")})
                at=end
            } else {require(c in "+-*/^();") {"Недопустимий символ: $c"};out.append(if(c==';') ',' else c);at++}
        }
        val result=try {Keval.eval(out.toString())} catch(_:Exception) {error("Перевірте вираз, дужки та аргументи функцій")}
        require(result.isFinite()) {"Результат не визначений: перевірте ділення на нуль і область функції"}
        return result
    }
}
