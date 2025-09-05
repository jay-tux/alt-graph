package com.jaytux.altgraph.layout

import com.jaytux.altgraph.core.GraphException
import com.jaytux.altgraph.core.IGraph
import com.jaytux.altgraph.layout.SumType.Companion.sum1
import com.jaytux.altgraph.layout.SumType.Companion.sum2
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.math.max

/**
 * A Sugiyama-style layout algorithm for "pseudo-forests" (such as control-flow graphs).
 *
 * This algorithm arranges the graph in layers, attempting to minimize edge crossings and distribute nodes evenly.
 * It treats the graph as a collection of disjoint acyclic graphs, disregarding back-edges during layout.
 *
 * This layout algorithm does not support freezing vertices; calling [freezeAt] will throw
 * [UnsupportedOperationException], and [unfreeze] is a no-op.
 * Additionally, [setGraph] and [setVertexSize] do not invalidate the cache.
 *
 * All mutation operations are synchronized, and thread-safe. However, the layout is not incremental, and doesn't track
 * graph changes. Any change to the graph or vertex sizes requires a full recomputation of the layout. The synchronized
 * operations are:
 * - Changing the graph ([setGraph]), measuring ([setVertexSize]),
 * - Querying layout-dependent values ([location], [boundingBox]),
 * - Computing the layout ([compute]).
 *
 * Locking is done via a simple spin-lock.
 *
 * @param V the vertex type
 * @param E the edge type
 * @param graph the graph to layout
 * @property horizontalMargin the horizontal margin between vertices in the same layer
 * @property disjoinXMargin the horizontal margin between disjoint subgraphs
 * @property interLayer the vertical margin between layers
 * @property ignoreInLayout a function that returns true if an edge should be ignored during layout (but are not inherently back-edges)
 * @property vertexSize a function that returns the size of a vertex, including its label offset
 *
 * @see ILayout
 */
class PseudoForestLayout<V, E>(
    graph: IGraph<V, E>,
    var horizontalMargin: Float,
    var disjoinXMargin: Float,
    var interLayer: Float,
    val ignoreInLayout: (E, LayoutPhase) -> Boolean = { _, _ -> false },
    vertexSize: (V) -> VertexSize
) : ILayout<V, E>
{
    /**
     * An enum representing the different phases of the layout process where edges can be ignored.
     * - [LAYERING]: during the layering phase, where back-edges are ignored to determine layers.
     * - [DISJOINTS]: during the disjoint graph computation phase, where edges connecting disjoint subgraphs can be ignored.
     * - [SLOT_ASSIGNMENT]: during the slot assignment phase, where certain edges may be ignored to optimize layout.
     */
    enum class LayoutPhase {
        LAYERING,
        DISJOINTS,
        SLOT_ASSIGNMENT
    }

    /**
     * A class representing data on the size of a vertex, including its label offset and size.
     *
     * @property vertex the size of the vertex itself
     * @property labelOffset the offset of the label relative to the vertex's center
     * @property labelSize the size of the label
     */
    data class VertexSize(val vertex: GSize, val labelOffset: GPoint, val labelSize: GSize) {
        /**
         * Calculates the full size of the vertex including its label and offset.
         *
         * @return the full size of the vertex
         */
        fun fullSize(): GSize { // TODO: check the math here
            val minX = 0 + labelOffset.x
            val minY = 0 + labelOffset.y
            val maxX = vertex.width + labelOffset.x + labelSize.width
            val maxY = vertex.height + labelOffset.y + labelSize.height
            return GSize(
                width = maxX - minX,
                height = maxY - minY
            )
        }

        /**
         * Calculates the center point of the vertex within its bounding box.
         *
         * @return the center point of the vertex
         */
        fun vCenterInBox(): GPoint { // TODO: check the math here
            return GPoint(
                x = labelOffset.x + vertex.width / 2,
                y = labelOffset.y + vertex.height / 2
            )
        }
    }
    private var _graph: IGraph<V, E> = graph
    private val _positions = mutableMapOf<V, GPoint>()
    private var _vertexSize: (V) -> VertexSize = vertexSize
    private var _boundingBox: GSize? = null

    @OptIn(ExperimentalAtomicApi::class)
    private var _lock: AtomicBoolean = AtomicBoolean(false)

    @OptIn(ExperimentalAtomicApi::class)
    private inline fun <R> locked(block: () -> R): R {
        while (!_lock.compareAndSet(expectedValue = false, newValue = true)) {
            // Do a big ol' spinny-spin wait
        }

        try {
            println("Took lock in ${Exception().stackTrace.first()}")
            val x = block()
            _lock.store(false) // unlock after operation
            return x
        }
        finally {
            println("Releasing lock in ${Exception().stackTrace.first()}")
            _lock.store(false) // we can safely unlock
        }
    }

    override fun graph(): IGraph<V, E> = _graph
    override fun setGraph(graph: IGraph<V, E>) { locked { _graph = graph } }

    /**
     * Sets the vertex measuring function.
     *
     * @param vertexSize a function that returns the size of a vertex, including its label offset
     */
    fun setVertexSize(vertexSize: (V) -> VertexSize) { locked { _vertexSize = vertexSize } }

    private class Conn<V> private constructor(var from: Vert<V>?, var to: Vert<V>?, private val _id: Int) {
        constructor(from: Vert<V>?, to: Vert<V>?) : this(from, to, _nextId++) {}

        override fun equals(other: Any?): Boolean = other is Conn<*> && other._id == _id
        override fun hashCode(): Int = _id.hashCode()
        override fun toString(): String = "C[${from?.x?.fold({ it.toString() }) { "C" } ?: "null"}->${to?.x?.fold({ it.toString() }) { "C" } ?: "null"}@$_id]"

        companion object {
            private var _nextId = 0
        }
    }
    private class Vert<V>(val x: SumType<V, Conn<V>>) {
        constructor(x: V): this(x.sum1())
        constructor(x: Conn<V>): this(x.sum2())

        override fun toString(): String = x.fold({ it.toString() }) { it.toString() }

        fun same(other: Vert<V>) = x.fold({ it1 ->
            other.x.fold({ it2 -> it1 == it2 }) { false }
        }) { it1 ->
            other.x.fold({ false }) { it2 -> it1 == it2 }
        }

        fun directParentOf(other: Vert<V>, graph: IGraph<V, *>): Boolean = x.fold({ it1 ->
            other.x.fold({ it2 -> graph.xToY(it1, it2) != null }) { it2 ->
                println("       - Checking direct parenthood between $it1 and dummy $it2 (${it2.from}): ${it2.from?.x == it1}")
                it2.from?.x == it1
            }
        }) { it1 ->
            it1.to!!.same(other)
        }
    }

    private fun buildChain(from: V, to: V, layerF: Int, layerT: Int): List<Vert<V>> {
        val first = Vert(from)
        val last = Vert(to)
        val chain = List(layerT - layerF - 1) { Vert(Conn<V>(null, null)) }

        chain.forEachIndexed { i, v ->
            if(i == 0) (v.x.asT2).from = first
            else (v.x.asT2).from = chain[i - 1]

            if(i == chain.size - 1) (v.x.asT2).to = last
            else (v.x.asT2).to = chain[i + 1]
        }

        println("     - Breaking edge $from -> $to with chain: $chain")
        return chain
    }

    private fun reachableFrom(start: V, phase: LayoutPhase): Set<V> {
        val seen = mutableSetOf<V>()
        val queue = ArrayDeque<V>()
        queue.add(start)

        while(!queue.isEmpty()) {
            val v = queue.removeFirst()
            if(seen.add(v)) {
                _graph.successors(v).forEach { (succ, edge) ->
                    if(ignoreInLayout(edge, phase)) return@forEach
                    if(succ !in seen) queue.addLast(succ)
                }
            }
        }

        return seen
    }

    private fun computeCrossings(lTop: List<Vert<V>>, lBot: List<Vert<V>>, edges: List<Pair<Vert<V>, Vert<V>>>): Int {
        var count = 0

        println("     - Computing crossings between layers:")
        println("       - Top: $lTop")
        println("       - Bot: $lBot")
        println("       - Edges: $edges")

        val conns = edges.map { (top, bot) -> lTop.indexOf(top) to lBot.indexOf(bot) }.sortedWith { (t1, b1), (t2, b2) ->
            if (t1 != t2) t1 - t2
            else b1 - b2
        }
        println("       - Connections (by index): $conns")

        conns.forEachIndexed { i, conn ->
            for(j in i + 1 until conns.size) {
                val other = conns[j]

                if(conn.first == other.first || conn.second == other.second) continue // shared vertex -> cannot cross

                val topFirst = conn.first < other.first
                val botFirst = conn.second < other.second

                if(topFirst != botFirst) {
                    println("         - Crossing between ${lTop[conn.first]}->${lBot[conn.second]} and ${lTop[other.first]}->${lBot[other.second]}")
                    count++
                }
            }
        }
        return count
    }

    override fun compute() {
        println("Acquiring lock")
        locked {
            print("Starting layouting")
            _positions.clear()

            // Assign a layer to each vertex by traversing depth-first and ignoring back-edges.
            val roots = _graph.roots()
            if (roots.isEmpty()) { // Only reachable nodes matter.
                _boundingBox = GSize(0.0f, 0.0f)
                return
            }
            val layers = mutableMapOf<V, Pair<Int, MutableSet<V>>>()
            val queue = ArrayDeque<Pair<V, Set<V>>>(roots.size * 2)
            queue.addAll(roots.map { it to emptySet() })
            println(" - Computing layers from roots: $roots")

            while (!queue.isEmpty()) {
                val (vertex, onPath) = queue.removeFirst()
                val (layer, dep) = layers.getOrPut(vertex) { 0 to mutableSetOf() }
                println("   - Visiting $vertex (layer $layer), path=$onPath, deps=$dep")

                val succLayer = layer + 1
                _graph.successors(vertex).forEach { (succ, edge) ->
                    if(ignoreInLayout(edge, LayoutPhase.LAYERING)) {
                        println("     - Ignoring edge $edge for layout")
                        return@forEach
                    }
                    if (succ in onPath) return@forEach
                    dep += succ

                    layers[succ]?.let { (l, sDep) ->
                        println("     - Successor $succ already had layer $l (might be increased, along with its dependents)")
                        dep += sDep

                        val delta = succLayer - l
                        if (delta > 0) {
                            layers[succ] = succLayer to (sDep)
                            sDep.forEach { dep ->
                                layers[dep] = layers[dep]?.let { (dl, dd) -> dl + delta to dd }
                                    ?: (succLayer to mutableSetOf())
                            }
                        }
                    } ?: run {
                        layers[succ] = succLayer to mutableSetOf()
                    }
                    println("     - Adding successor to queue: $succ (layer: ${layers[succ]?.first})")
                    queue.addLast(succ to onPath + vertex)
                }

                // ensure dependents are always up to date
                layers.values.filter { it.second.contains(vertex) }.forEach { (_, d) -> d.addAll(dep) }
            }
            println(" - Assigned layers:")
            layers.forEach { (v, p) -> println("   - Vertex $v: layer ${p.first}, dependents: ${p.second}") }

            // Cache node sizes
            val vertexSizes = layers.mapValues { (v, _) -> _vertexSize(v).let { it.fullSize() to it.vCenterInBox() } }

            // Compute layer y positions (and thus the bounding box height).
            val layerCount = layers.maxOf { it.value.first } + 1
            val layerHeights = MutableList(layerCount) { 0.0f }
            println(" - Have $layerCount layers")

            var minOffset = Float.POSITIVE_INFINITY
            var maxOffset = Float.NEGATIVE_INFINITY
            layers.forEach { (vertex, pair) ->
                val (layer, _) = pair
                val size = vertexSizes[vertex]!!
                layerHeights[layer] = max(layerHeights[layer], size.first.height)
                if(layer == 0) {
                    // Take into account vertex bounding box offset
                    val delta = size.second.y
                    if(delta < minOffset) minOffset = delta
                    if(delta > maxOffset) maxOffset = delta
                }
            }
            val offset = maxOffset - minOffset
            var totalHeight = 0.0f
            val layerY = MutableList(layerCount) { idx ->
                val y = totalHeight + layerHeights[idx] / 2 + offset
                totalHeight += layerHeights[idx] + interLayer
                y
            }

            println(" - Layer measurements: (height, y) = ${(layerHeights zip layerY)}")
            println(" - Layers with nodes:")
            for(i in 0 until layerCount) {
                val verts = layers.filter { it.value.first == i }.keys
                println("   - Layer $i: $verts")
            }

            // Compute disjoint graphs
            val disjoint = roots.fold(listOf<Set<V>>()) { acc, root ->
                val reachable = reachableFrom(root, LayoutPhase.DISJOINTS).toMutableSet()
                val dedup = acc.mapNotNull { other ->
                    val inter = reachable intersect other
                    if(inter.isEmpty()) other // fully disjoint -> keep
                    else { // not disjoint -> merge and remove
                        reachable.addAll(other)
                        null
                    }
                }.toMutableList()

                dedup.add(reachable)
                dedup
            }
            var currentXZero = 0.0f
            disjoint.forEach { sub ->
                println(" - Layouting disjoint subgraph: $sub")
                // Put each vertex in a list by layer
                val layered = List(layerCount) { layer ->
                    sub.mapNotNull {
                        if(layers[it]?.first == layer) Vert(it)
                        else null
                    }.toMutableList()
                }

                println("   - Initial layered vertices:")
                layered.forEachIndexed { idx, list -> println("     - Layer $idx: $list") }

                // Break up multi-layer edges with dummy nodes
                layered.forEachIndexed { idx, list ->
                    list.forEach { v ->
                        v.x.fold({ node ->
                            val successors = _graph.successors(node)
                            successors.forEach { (other, _) ->
                                val otherLayer = layers[other]?.first ?: return@forEach
                                if(otherLayer > idx + 1) {
                                    val chain = buildChain(node, other, idx, otherLayer)
                                    chain.forEachIndexed { offset, dummy ->
                                        layered[idx + offset + 1] += dummy
                                    }
                                }
                                else if(otherLayer < idx - 1) {
                                    val chain = buildChain(other, node, otherLayer, idx)
                                    chain.forEachIndexed { offset, dummy ->
                                        layered[otherLayer + offset + 1] += dummy
                                    }
                                }
                            }
                        }) {} // do nothing on dummy nodes
                    }
                }

                val layerWidths = MutableList(layerCount) { -horizontalMargin } // avoid double adding margin on 1st node

                // Layout roots
                layered[0].forEach { root ->
                    root.x.fold({ node ->
                        val w = vertexSizes[node]!!.first.width
                        layerWidths[0] += w + horizontalMargin
                    }) {}
                }

                // Layer-by-layer, assign x slots (not yet positions)
                for(i in 1 until layered.size) {
                    // Barycenter heuristic: average of parents' slots
                    val heuristic = { v: Vert<V> ->
                        val parents = layered[i - 1].mapIndexedNotNull { idx, p -> if(p.directParentOf(v, _graph)) idx.toFloat() else null }
                        parents.sum() / parents.size
                    }
                    layered[i].sortBy { heuristic(it) }

                    layered[i].forEach { v ->
                        v.x.fold({ node ->
                            val w = vertexSizes[node]!!.first.width
                            layerWidths[i] += w + horizontalMargin
                        }) { /* do nothing */ }
                    }

                    // TODO: try to do some swaps in order to minimize #crossings?
                }
                val maxWidth = layerWidths.max()

                // TODO: do some reorderings to minimize #crossings?
                println("   - Optimizing slot assignments")
                layered.forEachIndexed { idx, list ->
                    println("     - Layer $idx: $list")
                }

                val edges = mutableListOf<MutableList<Pair<Vert<V>, Vert<V>>>>()
                val crossings = mutableListOf<Int>()
                for(i in 1 until layered.size) {
                    edges.add(mutableListOf())
                    val current = edges[i - 1]

                    layered[i].forEach { vBot ->
                        val forVBot = layered[i - 1].filter {
                            println("       - Checking edge between $it and $vBot: ${it.directParentOf(vBot, _graph)} || ${vBot.directParentOf(it, _graph)}")
                            it.directParentOf(vBot, _graph) || vBot.directParentOf(it, _graph)
                        }.map { it to vBot }
                        current.addAll(forVBot)
                    }

                    val c = computeCrossings(layered[i - 1], layered[i], current)
                    crossings.add(c)
                    println("     - Connections between layer ${i - 1} and $i have $c crossings")
                }

                // Assign x positions
                layered.forEachIndexed { idx, layer ->
                    println("   - Positioning layer $idx")
                    var currentX = currentXZero + (maxWidth - layerWidths[idx]) / 2
                    layer.forEach { v ->
                        v.x.fold({ node ->
                            val offset = vertexSizes[node]!!.second
                            _positions[node] = GPoint(x = currentX + offset.x, y = layerY[idx] + offset.y)
                            println("     - Put vertex $node at ${_positions[node]}")
                            currentX += vertexSizes[node]!!.first.width + horizontalMargin
                        }) { /* do nothing */ }
                    }
                }

                // Update X-zero for the next disjoint graph
                currentXZero += maxWidth + disjoinXMargin
            }

            // Compute the bounding box
            // min x and y are 0
            _boundingBox = GSize(currentXZero - disjoinXMargin, layerY.last() + layerHeights.last() / 2 + offset)
            println("Done layouting")
        }
        println("Released lock")
    }

    override fun location(vertex: V): GPoint {
        if (vertex !in _graph.vertices()) throw GraphException.vertexNotFound(vertex)
        return _positions[vertex] ?: run {
            compute()
            _positions[vertex] ?: throw IllegalArgumentException("Vertex $vertex was not layout-ed: $_positions")
        }
    }

    override fun freezeAt(vertex: V, point: GPoint) = throw UnsupportedOperationException("PseudoForestLayout does not allow freezing vertices.")
    override fun unfreeze(vertex: V) { /* no-op: cannot freeze vertices */ }

    override fun boundingBox(): GSize = locked { _boundingBox ?: run { compute(); _boundingBox!! } }
}