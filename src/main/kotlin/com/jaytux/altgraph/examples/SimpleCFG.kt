package com.jaytux.altgraph.examples

import com.jaytux.altgraph.core.BaseGraph
import com.jaytux.altgraph.core.IGraph
import com.jaytux.altgraph.layout.PseudoForestLayout
import com.jaytux.altgraph.swing.DefaultVertexComponent
import com.jaytux.altgraph.swing.GraphPane
import javax.swing.JFrame
import javax.swing.SwingUtilities

fun getGraph(): IGraph<String, Int> {
    val graph = BaseGraph<String, Int>()
    // vertices
    val entry = graph.addVertex("[ENTRY]", true)
    val exit = graph.addVertex("[EXIT]")
    val labels = intArrayOf(198, 200, 201, 202, 203, 204, 205, 206, 207, 208, 209, 210).associateWith { graph.addVertex(".label_$it") }

    var count = 0
    graph.connect(entry, labels[198]!!, count++)
    arrayOf(
        198 to 200, 200 to 201, 200 to 202, 201 to 203, 201 to 204, 203 to 200, 204 to 205, 205 to 208, 208 to 209,
        209 to 200, 209 to 210, 210 to 208, 204 to 206, 206 to 207, 207 to 208
    ).forEach { (from, to) -> graph.connect(labels[from]!!, labels[to]!!, count++) }
    graph.connect(labels[202]!!, exit, count++)
    return graph
}

fun getPane(graph: IGraph<String, Int>): GraphPane<String, Int> {
    val pane = GraphPane(graph) { pane, graph ->
        PseudoForestLayout(graph, 10.0f, 20.0f, 10.0f) { v ->
            (pane.getComponentFor(v) as DefaultVertexComponent).vertexSize()
        }
    }
    return pane
}

fun main() {
    val graph = getGraph()
    val pane = getPane(graph)

    // show pane in window
    SwingUtilities.invokeLater {
        val frame = JFrame("Simple Control Flow Graph")
        frame.defaultCloseOperation = JFrame.EXIT_ON_CLOSE
        frame.setSize(800, 600)
        frame.add(pane)
        frame.pack()
        frame.setLocationRelativeTo(null)
        frame.isVisible = true
    }
}