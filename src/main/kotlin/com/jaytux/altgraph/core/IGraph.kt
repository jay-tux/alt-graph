package com.jaytux.altgraph.core

interface IGraph<V, E> {
    fun vertices(): Set<V>
    fun edges(): Map<E, Pair<V, V>>
    fun roots(): Set<V>

    fun successors(vertex: V): Map<V, E> =
        edges().filter { it.value.first == vertex }
            .map { (edge, pair) -> pair.second to edge }.toMap()

    fun predecessors(vertex: V): Map<V, E> =
        edges().filter { it.value.second == vertex }
            .map { (edge, pair) -> pair.first to edge }.toMap()

    fun xToY(x: V, y: V): E? = edges().entries.firstOrNull { it.value == x to y }?.key
}

interface IMutableGraph<V, E> : IGraph<V, E> {
    fun addVertex(vertex: V, isRoot: Boolean = false): V
    fun removeVertex(vertex: V)
    fun connect(from: V, to: V, edge: E): E
    fun disconnect(from: V, to: V)
    fun removeEdge(edge: E)
}

class GraphException(message: String) : RuntimeException(message) {
    companion object {
        fun <V> vertexAlreadyExists(vertex: V) =
            GraphException("Vertex '$vertex' already exists in this graph.")
        fun <E> edgeAlreadyExists(edge: E) =
            GraphException("Edge '$edge' already exists in this graph.")
        fun <V> edgeBetweenAlreadyExists(from: V, to: V) =
            GraphException("Edge from '$from' to '$to' already exists in this graph.")

        fun <V> vertexNotFound(vertex: V) =
            GraphException("Vertex '$vertex' not found in this graph.")
        fun <V> noEdgeFound(from: V, to: V) =
            GraphException("No edge found from '$from' to '$to' in this graph.")
        fun <E> edgeNotFound(edge: E) =
            GraphException("Edge '$edge' not found in this graph.")
    }
}