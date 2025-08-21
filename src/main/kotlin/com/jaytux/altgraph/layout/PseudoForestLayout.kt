package com.jaytux.altgraph.layout

import com.jaytux.altgraph.core.GraphException
import com.jaytux.altgraph.core.IGraph
import com.jaytux.altgraph.layout.SumType.Companion.sum1
import com.jaytux.altgraph.layout.SumType.Companion.sum2
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.math.max

class PseudoForestLayout<V, E, P : IPoint<P>, S : ISize<S>>(
    graph: IGraph<V, E>,
    var horizontalMargin: Float,
    var disjoinXMargin: Float,
    var interLayer: Float,
    val pointZero: P, val sizeZero: S,
    vertexSize: (V) -> VertexSize<P, S>
) : ILayout<V, E, P, S> {
    data class VertexSize<P : IPoint<P>, S : ISize<S>>(val vertex: S, val labelOffset: P, val labelSize: S) {
        fun fullSize(): S { // TODO: check the math here
            val minX = 0 + labelOffset.x()
            val minY = 0 + labelOffset.y()
            val maxX = vertex.width() + labelOffset.x() + labelSize.width()
            val maxY = vertex.height() + labelOffset.y() + labelSize.height()
            return vertex.copy(
                width = maxX - minX,
                height = maxY - minY
            )
        }

        fun vCenterInBox(): P { // TODO: check the math here
            return labelOffset.copy(
                x = labelOffset.x() + vertex.width() / 2,
                y = labelOffset.y() + vertex.height() / 2
            )
        }
    }
    private var _graph: IGraph<V, E> = graph
    private val _positions = mutableMapOf<V, P>()
    private var _vertexSize: (V) -> VertexSize<P, S> = vertexSize
    private var _boundingBox: S? = null

    @OptIn(ExperimentalAtomicApi::class)
    private var _lock: AtomicBoolean = AtomicBoolean(false)

    @OptIn(ExperimentalAtomicApi::class)
    private inline fun <R> locked(block: () -> R): R {
        while (!_lock.compareAndSet(expectedValue = false, newValue = true)) {
            // Do a big ol' spinny-spin wait
        }

        try {
            val x = block()
            _lock.store(false) // unlock after operation
            return x
        }
        finally {
            _lock.store(false) // we can safely unlock
        }
    }

    override fun graph(): IGraph<V, E> = _graph
    override fun setGraph(graph: IGraph<V, E>) { locked { _graph = graph } }
    fun setVertexSize(vertexSize: (V) -> VertexSize<P, S>) { locked { _vertexSize = vertexSize } }

    // Either a vertex, or a dummy node to break up multi-layer-spanning edges
    private data class Connector<V>(
        var from: LayeredVertex<V>,
        var to: LayeredVertex<V>
    )
    private data class LayeredVertex<V>(
        val x: SumType<V, Connector<V>>
    ) {
        constructor(x: V): this(x.sum1())
        constructor(x: Connector<V>): this(x.sum2())

        fun same(other: LayeredVertex<V>) = x.fold({ it1 ->
            other.x.fold({ it2 -> it1 == it2 }) { false }
        }) { it1 ->
            other.x.fold({ false }) { it2 -> it1.from == it2.from && it1.to == it2.to }
        }

        // true is this is a direct parent of the other vertex/connector
        fun directParentOf(other: LayeredVertex<V>, graph: IGraph<V, *>): Boolean =
            x.fold({ xx ->
                // x is a vertex
                other.x.fold({
                    // other is a vertex
                    graph.xToY(xx, it) != null
                }) {
                    // other is a connector
                    it.from.same(this)
                }
            }) { xx ->
                // x is a connector -> we need to connect to other
                xx.to.same(other)
            }
    }
    private data class PreConnector<V>(
        var x: SumType<LayeredVertex<V>, PreConnector<V>>?,
        var y: SumType<LayeredVertex<V>, PreConnector<V>>?
    )
    private fun realVertex(v: V) = LayeredVertex(v.sum1())
    private fun buildChain(from: V, to: V, layerF: Int, layerT: Int): List<LayeredVertex<V>> {
        val chain = mutableListOf(LayeredVertex(Connector(LayeredVertex(from), LayeredVertex(to))))
        while(chain.size < layerT - layerF - 1) {
            val last = chain.last() // last is always Connector<V>, and last.to is always V (== to)
            val lastX = (last.x as SumType.SumT2<Connector<V>>).value
            val next = LayeredVertex(Connector(last, lastX.to))
            lastX.to = next // reconnect
            chain += next
        }
        return chain
    }

    override fun compute() {
        locked {
            _positions.clear()

            // Assign a layer to each vertex by traversing depth-first and ignoring back-edges.
            val roots = _graph.roots()
            if (roots.isEmpty()) { // Only reachable nodes matter.
                _boundingBox = sizeZero
                return
            }
            val layers = mutableMapOf<V, Pair<Int, MutableSet<V>>>()
            val queue = ArrayDeque<Pair<V, Set<V>>>(roots.size * 2)
            queue.addAll(roots.map { it to emptySet() })

            while (!queue.isEmpty()) {
                val (vertex, onPath) = queue.removeFirst()
                val (layer, dep) = layers.getOrPut(vertex) { 0 to mutableSetOf() }

                val succLayer = layer + 1
                _graph.successors(vertex).forEach { (succ, _) ->
                    dep += succ

                    if (succ in onPath) return@forEach
                    layers[succ]?.let { (l, sDep) ->
                        val delta = succLayer - l
                        if (delta > 0) {
                            layers[succ] = succLayer to (sDep)
                            sDep.forEach { dep ->
                                layers[dep] = layers[dep]?.let { (dl, dd) -> dl + delta to dd }
                                    ?: (succLayer to mutableSetOf())
                            }
                        }
                    }
                    queue.addLast(succ to onPath + vertex)
                }
            }

            // Cache node sizes
            val vertexSizes = layers.mapValues { (v, _) -> _vertexSize(v).let { it.fullSize() to it.vCenterInBox() } }

            // Compute layer y positions (and thus the bounding box height).
            val layerCount = layers.maxOf { it.value.first }
            val layerHeights = MutableList(layerCount) { 0.0f }

            var minOffset = Float.POSITIVE_INFINITY
            var maxOffset = Float.NEGATIVE_INFINITY
            layers.forEach { (vertex, pair) ->
                val (layer, _) = pair
                val size = vertexSizes[vertex]!!
                layerHeights[layer] = max(layerHeights[layer], size.first.height())
                if(layer == 0) {
                    // Take into account vertex bounding box offset
                    val delta = size.second.y()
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

            // Compute disjoint graphs
            val disjoint = roots.fold(listOf<Set<V>>()) { acc, root ->
                val reachable = layers[root]?.second?.toMutableSet() ?: return@fold acc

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
                // Put each vertex in a list by layer
                val layered = List(layerCount) { layer ->
                    sub.mapNotNull {
                        if(layers[it]?.first == layer) realVertex(it)
                        else null
                    }.toMutableList()
                }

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
                            }
                        }) {} // do nothing on dummy nodes
                    }
                }

                val layerWidths = MutableList(layerCount) { -horizontalMargin } // avoid double adding margin on 1st node
                // Layer-by-layer, assign x slots (not yet positions)
                for(i in 1 until layered.size) {
                    // Barycenter heuristic: average of parents' slots
                    val heuristic = { v: LayeredVertex<V> ->
                        val parents = layered[i - 1].mapIndexedNotNull { idx, p -> if(p.directParentOf(v, _graph)) idx.toFloat() else null }
                        parents.sum() / parents.size
                    }
                    layered[i].sortBy { heuristic(it) }

                    layered[i].forEach { v ->
                        v.x.fold({ node ->
                            val w = vertexSizes[node]!!.first.width()
                            layerWidths[i] += w + horizontalMargin
                        }) { /* do nothing */ }
                    }

                    // TODO: try to do some swaps in order to minimize #crossings?
                }
                val maxWidth = layerWidths.max()

                // TODO: do some reorderings to minimize #crossings?

                // Assign x positions
                layered.forEachIndexed { idx, layer ->
                    var currentX = currentXZero + (maxWidth - layerWidths[idx]) / 2
                    layer.forEach { v ->
                        v.x.fold({ node ->
                            val offset = vertexSizes[node]!!.second
                            _positions[node] = pointZero.copy(x = currentX + offset.x(), y = layerY[idx] + offset.y())
                            currentX += vertexSizes[node]!!.first.width() + horizontalMargin
                        }) { /* do nothing */ }
                    }
                }

                // Update X-zero for the next disjoint graph
                currentXZero += maxWidth + disjoinXMargin
            }

            // Compute the bounding box
            // min x and y are 0
            _boundingBox = sizeZero.copy(currentXZero - disjoinXMargin, layerY.last() + layerHeights.last() / 2 + offset)
        }
    }

    override fun location(vertex: V): P {
        if(vertex !in _graph.vertices()) throw GraphException.vertexNotFound(vertex)
        return _positions[vertex] ?: run {
            compute()
            _positions[vertex]!!
        }
    }

    override fun freezeAt(vertex: V, point: P) = throw UnsupportedOperationException("PseudoForestLayout does not allow freezing vertices.")
    override fun unfreeze(vertex: V) { /* no-op: cannot freeze vertices */ }

    override fun boundingBox(): S = _boundingBox ?: run { compute(); _boundingBox!! }
}