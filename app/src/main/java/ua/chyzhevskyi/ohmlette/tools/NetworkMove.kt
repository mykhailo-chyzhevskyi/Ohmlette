package ua.chyzhevskyi.ohmlette.tools

import ua.chyzhevskyi.ohmlette.calculations.components.NetworkNode
import ua.chyzhevskyi.ohmlette.calculations.components.PassiveNetwork

internal data class NetworkMoveResult(val root:NetworkNode,val selectedPath:List<Int>)

private fun List<Int>.startsWithPath(prefix:List<Int>)=size>=prefix.size && take(prefix.size)==prefix

private fun checkedNode(root:NetworkNode,path:List<Int>):NetworkNode {
    var node=root
    path.forEach {index->
        val group=node as? NetworkNode.Group ?: throw IllegalArgumentException("Шлях проходить через компонент")
        require(index in group.children.indices) {"Елемент мережі вже недоступний"}
        node=group.children[index]
    }
    return node
}

private fun subtreeDepth(node:NetworkNode):Int=when(node) {
    is NetworkNode.Part->0
    is NetworkNode.Group->node.children.maxOfOrNull {1+subtreeDepth(it)}?:0
}

private fun validateMove(root:NetworkNode,source:List<Int>,destination:List<Int>) {
    require(source.isNotEmpty()) {"Основну групу перемістити неможливо"}
    val moved=checkedNode(root,source)
    require(checkedNode(root,destination) is NetworkNode.Group) {"Оберіть групу призначення"}
    require(!destination.startsWithPath(source)) {"Не можна перемістити групу в себе або її нащадка"}
    require(destination!=source.dropLast(1)) {"Для цієї групи використайте зміну порядку"}
    require(destination.size+1+subtreeDepth(moved)<=32) {"Переміщення створить надто глибоку мережу"}
}

internal fun canMoveNetworkNode(root:NetworkNode,source:List<Int>,destination:List<Int>):Boolean=
    runCatching {validateMove(root,source,destination)}.isSuccess

/** Paths refer to the original tree. Removal shifts later siblings, including the destination's
 * ancestor. Preserve every other node/group (even an emptied source group) and append at the end. */
internal fun moveNetworkNode(root:NetworkNode,source:List<Int>,destination:List<Int>):NetworkMoveResult {
    validateMove(root,source,destination)
    val moved=checkedNode(root,source)
    val parent=source.dropLast(1)
    val removed=PassiveNetwork.update(root,parent) {node->
        val group=node as NetworkNode.Group
        group.copy(children=group.children.filterIndexed {index,_->index!=source.last()})
    }
    val shifted=destination.toMutableList()
    if(destination.startsWithPath(parent) && destination.size>parent.size && destination[parent.size]>source.last()) {
        shifted[parent.size]--
    }
    val target=checkedNode(removed,shifted) as NetworkNode.Group
    val updated=PassiveNetwork.update(removed,shifted) {node->
        val group=node as NetworkNode.Group
        group.copy(children=group.children+moved)
    }
    return NetworkMoveResult(updated,shifted+target.children.size)
}
