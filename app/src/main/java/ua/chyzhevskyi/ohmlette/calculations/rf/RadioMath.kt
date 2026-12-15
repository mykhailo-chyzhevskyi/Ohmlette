package ua.chyzhevskyi.ohmlette.calculations.rf

import ua.chyzhevskyi.ohmlette.calculations.core.*
import kotlin.math.*

object RadioMath {
    fun power(value:Double,impedance:Double,fromDbm:Boolean):Calculation {
        positive(impedance);finite(value);if(!fromDbm) positive(value)
        val watts=if(fromDbm) 1e-3*10.0.pow(value/10) else value
        positive(watts)
        return Calculation(listOf(Measure("Потужність",watts,"Вт"),Measure("Рівень",10*log10(watts/1e-3),"dBm"),Measure("Напруга RMS",sqrt(watts*impedance),"В")),listOf("Реальне резистивне навантаження; dBm відносно 1 мВт. Напруга RMS на самому навантаженні."))
    }
    fun decibels(value:Double,voltage:Boolean,fromDb:Boolean):Calculation {
        finite(value);val factor=if(voltage) 20 else 10
        val ratio=if(fromDb) 10.0.pow(value/factor) else {positive(value);value}
        return Calculation(listOf(Measure("Відношення",ratio,"×"),Measure("Підсилення / ослаблення",factor*log10(ratio),"dB")),listOf(if(voltage) "20·log₁₀(V₂/V₁); для висновку про потужність опори мають бути однаковими." else "10·log₁₀(P₂/P₁)."))
    }
    fun reflection(value:Double,mode:Int):Calculation {
        finite(value)
        val gamma=when(mode) {0->{require(value>=1);(value-1)/(value+1)};1->{positive(value);10.0.pow(-value/20)};else->{require(value>=0 && value<1);value}}
        val results=mutableListOf(Measure("Модуль Γ",gamma,""),Measure("КСХН",(1+gamma)/(1-gamma),""),Measure("Відбита потужність",gamma*gamma*100,"%"))
        if(gamma>0) results.add(Measure("Return loss",-20*log10(gamma),"dB"))
        return Calculation(results,if(gamma==0.0) listOf("Ідеальне узгодження: return loss → ∞.") else emptyList())
    }
    fun antenna(frequency:Double,shortening:Double):Calculation {
        positive(frequency);require(shortening>0 && shortening<=1)
        val wavelength=299792458.0/frequency
        return Calculation(listOf(Measure("Довжина хвилі у вакуумі",wavelength,"м"),Measure("Чверть хвилі з коефіцієнтом",wavelength*shortening/4,"м"),Measure("Пів хвилі з коефіцієнтом",wavelength*shortening/2,"м")),listOf("Стартова геометрична оцінка; реальна антена потребує налаштування."))
    }

    fun attenuator(loss:Double,z:Double,pi:Boolean):Calculation {
        positive(loss,z);require(loss<=100) {"Підтримується ослаблення до 100 dB"}
        val k=10.0.pow(loss/20)
        val series=if(pi) z*(k*k-1)/(2*k) else z*(k-1)/(k+1)
        val shunt=if(pi) z*(k+1)/(k-1) else 2*z*k/(k*k-1)
        val actualSeries=ua.chyzhevskyi.ohmlette.Engineering.nearest(series,24).first().resistance
        val actualShunt=ua.chyzhevskyi.ohmlette.Engineering.nearest(shunt,24).first().resistance
        val a=1+actualSeries/actualShunt
        val b=if(pi) actualSeries else 2*actualSeries+actualSeries*actualSeries/actualShunt
        val c=if(pi) 2/actualShunt+actualSeries/(actualShunt*actualShunt) else 1/actualShunt
        val actual=20*log10((2*a+b/z+c*z)/2)
        return Calculation(listOf(Measure(if(pi) "Послідовний резистор" else "Кожен із двох послідовних",series,"Ом"),Measure(if(pi) "Кожен із двох шунтів" else "Шунтувальний резистор",shunt,"Ом"),Measure("Послідовний після E24",actualSeries,"Ом"),Measure("Шунт після E24",actualShunt,"Ом"),Measure("Внесене ослаблення після E24",actual,"dB")),listOf("${if(pi) "π" else "T"}-атенюатор, однакові реальні опори джерела й навантаження. Фактичне ослаблення після округлення обчислено через ABCD-матрицю; узгодження вже не ідеальне."))
    }
    fun link(tx:Double,txGain:Double,rxGain:Double,losses:Double,sensitivity:Double,f:Double,distance:Double):Calculation {
        positive(f,distance);require(losses>=0)
        val fspl=20*log10(4*PI*distance*f/299792458.0)
        val rx=tx+txGain+rxGain-losses-fspl
        return Calculation(listOf(Measure("Прийнята потужність",rx,"dBm"),Measure("Запас до чутливості",rx-sensitivity,"dB"),Measure("Втрати вільного простору",fspl,"dB")),listOf("Модель Фріса у дальньому полі й прямій видимості. Перешкоди, багатопроменевість і завмирання не враховані; це не гарантія дальності."))
    }
    fun lora(sf:Double,bw:Double,cr:Double,payload:Double,preamble:Double,crc:Boolean,implicit:Boolean):Calculation {
        require(sf==floor(sf) && sf in 7.0..12.0 && bw in listOf(125000.0,250000.0,500000.0)) {"SF 7…12; BW 125k, 250k або 500k"}
        require(cr==floor(cr) && cr in 1.0..4.0 && payload==floor(payload) && payload in 0.0..255.0 && preamble==floor(preamble) && preamble in 6.0..65535.0) {"CR 1…4 (4/5…4/8); payload 0…255 байтів; преамбула 6…65535 символів"}
        val symbol=2.0.pow(sf)/bw;val de=if(symbol>=.016) 1 else 0
        val symbols=8+max(ceil((8*payload-4*sf+28+(if(crc) 16 else 0)-(if(implicit) 20 else 0))/(4*(sf-2*de)))*(cr+4),0.0)
        val pre=(preamble+4.25)*symbol
        return Calculation(listOf(Measure("Time on Air",pre+symbols*symbol,"с"),Measure("Преамбула",pre,"с"),Measure("Дані",symbols*symbol,"с"),Measure("Один символ",symbol,"с")),listOf("Формула Semtech AN1200.13, звичайний LoRa SF7…12. Low Data Rate Optimization: ${if(de==1) "увімкнено" else "вимкнено"}. Payload — усі байти, передані радіомодулю; для LoRaWAN врахуйте службові заголовки. Це не перевірка регіональних обмежень ефіру."))
    }
}
