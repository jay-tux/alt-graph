package com.jaytux.altgraph.examples

import com.jaytux.altgraph.core.BaseGraph
import com.jaytux.altgraph.core.IGraph
import com.jaytux.altgraph.layout.PseudoForestLayout
import com.jaytux.altgraph.swing.DefaultVertexComponent
import com.jaytux.altgraph.swing.GraphPane
import com.jaytux.altgraph.swing.QuadraticEdge
import java.awt.Color
import javax.swing.JFrame
import javax.swing.SwingUtilities

data class Edge(val id: Int, val isWrite: Boolean)
fun getRegGraph(): IGraph<String, Edge> {
    val graph = BaseGraph<String, Edge>()
    val allowed = setOf(633, 631, 632, 634, 638, 635, 636)
    val roots = listOf(647, 645, 643, 530, 519, 512, 513, 522, 523, 631, 632, 633, 655).sorted().filter { it in allowed }
    val others = listOf(533, 550, 547, 552, 637, 638, 635, 634, 548, 659, 657, 636, 639, 557, 642, 640, 644, 646, 648, 650, 652, 653, 654, 656, 658).sorted().filter { it in allowed }

    val regs = roots.associateWith { graph.addVertex("%reg$it", true) } + others.associateWith { graph.addVertex("%reg$it", false) }

    var count = 0
    val normal = listOf(
        647 to 648, 645 to 646, 519 to 533, 519 to 557, 519 to 639, 512 to 550, 512 to 547, 513 to 552, 522 to 659, 522 to 657, 523 to 637, 631 to 638, 631 to 635,
        632 to 634, 633 to 634, 633 to 636, 547 to 548, 637 to 659, 637 to 557, 637 to 639, 637 to 657, 635 to 636, 639 to 642, 639 to 640, 639 to 644, 646 to 648,
        648 to 650, 639 to 648, 639 to 650, 639 to 653, 650 to 652, 650 to 652, 650 to 656, 650 to 654, 652 to 653, 654 to 656, 655 to 656, 650 to 658, 557 to 642,
        557 to 654, 644 to 646, 657 to 658
    ).filter{ (f,s) -> f in allowed && s in allowed }.map { it to false }
    val writes = listOf(
        656 to 643, 550 to 519, 548 to 513, 552 to 522, 658 to 522, 637 to 522, 636 to 631, 634 to 631
    ).filter{ (f,s) -> f in allowed && s in allowed }.map { it to true }
    (normal + writes).forEach { (p, isWrite) ->
        val (from, to) = p
        graph.connect(regs[from]!!, regs[to]!!, Edge(count++, isWrite))
    }

    return graph
}

fun getRegPane(graph: IGraph<String, Edge>): GraphPane<String, Edge> = GraphPane(graph) { pane, graph ->
    PseudoForestLayout(graph, 10.0f, 20.0f, 10.0f, { it, p -> it.isWrite && p == PseudoForestLayout.LayoutPhase.LAYERING }) { v ->
        (pane.getComponentFor(v) as DefaultVertexComponent).vertexSize()
    }
}.also { pane ->
    val edge = QuadraticEdge<Edge>(
        delta = 0.0f,
        color = { if(it.isWrite) Color.ORANGE.darker() else Color.BLACK }
    )
    pane.setEdgeRenderer(edge)
}

fun main() {
    val graph = getRegGraph()
    val pane = getRegPane(graph)

    SwingUtilities.invokeLater {
        val frame = JFrame("Simple Register Dependency Graph")
        frame.defaultCloseOperation = JFrame.EXIT_ON_CLOSE
        frame.setSize(800, 600)
        frame.add(pane)
        frame.pack()
        frame.setLocationRelativeTo(null)
        frame.isVisible = true
    }
}