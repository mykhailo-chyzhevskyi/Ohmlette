package ua.chyzhevskyi.ohmlette.tools

import org.junit.Assert.*
import org.junit.Test
import ua.chyzhevskyi.ohmlette.calculations.components.Connection
import ua.chyzhevskyi.ohmlette.calculations.components.NetworkNode
import ua.chyzhevskyi.ohmlette.calculations.components.PassiveNetwork

class NetworkMoveTest {
    private fun group(vararg children:NetworkNode)=NetworkNode.Group(Connection.SERIES,children.toList())
    private val a=NetworkNode.Part("1k","2")
    private val b=NetworkNode.Part("2k","5")
    private val c=NetworkNode.Part("3k","10")

    @Test fun destinationAfterRemovedSourceIsRebasedAndUnrelatedNodesRemain() {
        val untouched=group(c)
        val target=NetworkNode.Group(Connection.PARALLEL,listOf(b))
        val original=group(a,target,untouched)
        val moved=moveNetworkNode(original,listOf(0),listOf(1))
        assertEquals(listOf(0,1),moved.selectedPath)
        assertEquals(group(target.copy(children=listOf(b,a)),untouched),moved.root)
        assertEquals(a,PassiveNetwork.nodeAt(moved.root,moved.selectedPath))
        assertEquals(listOf(a,target,untouched),original.children)
    }

    @Test fun destinationBeforeSourceKeepsItsIndexAndSubtree() {
        val target=group(c)
        val subtree=NetworkNode.Group(Connection.PARALLEL,listOf(a,b))
        val moved=moveNetworkNode(group(target,subtree),listOf(1),listOf(0))
        assertEquals(listOf(0,1),moved.selectedPath)
        assertEquals(subtree,PassiveNetwork.nodeAt(moved.root,moved.selectedPath))
        assertEquals(group(target.copy(children=listOf(c,subtree))),moved.root)
    }

    @Test fun destinationNestedUnderLaterSiblingRebasesOnlySharedRemovalLevel() {
        val nested=group(b)
        val original=group(a,group(c,nested))
        val moved=moveNetworkNode(original,listOf(0),listOf(1,1))
        assertEquals(listOf(0,1,1),moved.selectedPath)
        assertEquals(group(group(c,group(b,a))),moved.root)
    }

    @Test fun movingToAncestorAppendsAndPreservesEmptiedSourceGroup() {
        val sourceParent=NetworkNode.Group(Connection.PARALLEL,listOf(a))
        val original=group(sourceParent,b)
        val moved=moveNetworkNode(original,listOf(0,0),emptyList())
        assertEquals(listOf(2),moved.selectedPath)
        assertEquals(group(sourceParent.copy(children=emptyList()),b,a),moved.root)
    }

    @Test fun movingBetweenNestedSiblingsDoesNotChangeUnrelatedPaths() {
        val original=group(group(a),group(b),c)
        val moved=moveNetworkNode(original,listOf(0,0),listOf(1))
        assertEquals(listOf(1,1),moved.selectedPath)
        assertEquals(c,PassiveNetwork.nodeAt(moved.root,listOf(2)))
        assertEquals(group(group(),group(b,a),c),moved.root)
    }

    @Test fun canAppendToEmptyDestinationAndSelectItsFirstChild() {
        val original=group(group(a,b),group())
        val moved=moveNetworkNode(original,listOf(0,1),listOf(1))
        assertEquals(listOf(1,0),moved.selectedPath)
        assertEquals(group(group(a),group(b)),moved.root)
    }

    @Test fun rejectsRootSelfDescendantAndCurrentParent() {
        val original=group(group(a,group(b)),c)
        assertFalse(canMoveNetworkNode(original,emptyList(),listOf(0)))
        assertFalse(canMoveNetworkNode(original,listOf(0),listOf(0)))
        assertFalse(canMoveNetworkNode(original,listOf(0),listOf(0,1)))
        assertFalse(canMoveNetworkNode(original,listOf(0,0),listOf(0)))
        assertThrows(IllegalArgumentException::class.java) {moveNetworkNode(original,listOf(0),listOf(0,1))}
    }

    @Test fun rejectsMissingNegativeAndPartDestinationPathsWithoutMutation() {
        val original=group(group(a),b)
        assertFalse(canMoveNetworkNode(original,listOf(-1),listOf(0)))
        assertFalse(canMoveNetworkNode(original,listOf(8),listOf(0)))
        assertFalse(canMoveNetworkNode(original,listOf(0,0),listOf(1)))
        assertFalse(canMoveNetworkNode(original,listOf(0,0),listOf(2)))
        assertEquals(group(group(a),b),original)
    }

    @Test fun rejectsMoveBeyondCalculationDepthLimit() {
        var nested:NetworkNode=group()
        repeat(31) {nested=group(nested)}
        val original=group(a,nested)
        val deepDestination=listOf(1)+List(31) {0}
        assertFalse(canMoveNetworkNode(original,listOf(0),deepDestination))
    }
}
