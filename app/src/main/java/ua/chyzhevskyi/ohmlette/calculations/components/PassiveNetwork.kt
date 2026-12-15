package ua.chyzhevskyi.ohmlette.calculations.components

import ua.chyzhevskyi.ohmlette.calculations.core.EngineeringExpression
import kotlin.math.*

enum class Connection {SERIES,PARALLEL}
enum class ComponentKind {RESISTOR,CAPACITOR}
sealed interface NetworkNode {
    data class Part(val text:String="1k",val tolerance:String="1"):NetworkNode
    data class Group(val connection:Connection,val children:List<NetworkNode>):NetworkNode
}
data class NetworkValue(val nominal:Double,val minimum:Double,val maximum:Double,val parts:Int)
object PassiveNetwork {
    fun calculate(node:NetworkNode,kind:ComponentKind,depth:Int=0):NetworkValue {
        require(depth<=32) {"Мережа надто глибоко вкладена"}
        return when(node) {
            is NetworkNode.Part->{val v=EngineeringExpression.evaluate(node.text);val t=EngineeringExpression.evaluate(node.tolerance);require(v>0 && t>=0 && t<100) {"Номінал > 0, допуск від 0 до 100%, не включно"};NetworkValue(v,v*(1-t/100),v*(1+t/100),1)}
            is NetworkNode.Group->{
                require(node.children.isNotEmpty()) {"Додайте компонент у порожню групу"}
                val values=node.children.map {calculate(it,kind,depth+1)}
                val add=(node.connection==Connection.SERIES)==(kind==ComponentKind.RESISTOR)
                fun combine(list:List<Double>):Double = if(add) list.sum() else {val scale=list.min();scale/list.sumOf {scale/it}}
                NetworkValue(combine(values.map {it.nominal}),combine(values.map {it.minimum}),combine(values.map {it.maximum}),values.sumOf {it.parts})
            }
        }.also {require(listOf(it.nominal,it.minimum,it.maximum).all {n->n.isFinite() && n>0}) {"Мережа виходить за діапазон обчислень"}}
    }
    fun nodeAt(root:NetworkNode,path:List<Int>):NetworkNode = if(path.isEmpty()) root else nodeAt((root as NetworkNode.Group).children[path.first()],path.drop(1))
    fun update(root:NetworkNode,path:List<Int>,change:(NetworkNode)->NetworkNode):NetworkNode = if(path.isEmpty()) change(root) else {
        root as NetworkNode.Group;root.copy(children=root.children.mapIndexed {i,n->if(i==path.first()) update(n,path.drop(1),change) else n})
    }
}
