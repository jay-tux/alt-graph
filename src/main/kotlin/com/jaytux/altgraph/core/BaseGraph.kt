package com.jaytux.altgraph.core

/**
 * A mutable directed graph implementation, with arbitrary vertex and edge types. Supports marking vertices as "roots"
 * during addition.
 *
 * Vertices and edges must be unique (no duplicates allowed). Edges are directed, and there can be at most one edge
 * from a given vertex `A` to another vertex `B`.
 *
 * All operations that attempt to violate these constraints will throw a [GraphException].
 *
 * @param V The vertex type.
 * @param E The edge type.
 * @see [IMutableGraph]
 * @see [IGraph]
 */
open class BaseGraph<V, E> : IMutableGraph<V, E> {
    private val _vertices = mutableMapOf<V, Boolean>()
    // [from] -> {e: exists v s.t. e = (from, v)}
    private val _existing = mutableMapOf<V, MutableSet<E>>()
    // [edge] -> (from, to)
    private val _edges = mutableMapOf<E, Pair<V, V>>()

    private inner class BaseGraphImmutable : IGraph<V, E> {
        override fun vertices(): Set<V> = this@BaseGraph.vertices()
        override fun edges(): Map<E, Pair<V, V>> = this@BaseGraph.edges()
        override fun roots(): Set<V> = this@BaseGraph.roots()
    }

    override fun vertices(): Set<V> = _vertices.keys
    override fun edges(): Map<E, Pair<V, V>> = _edges
    override fun roots(): Set<V> = _vertices.filter { it.value }.keys

    override fun addVertex(vertex: V, isRoot: Boolean): V {
        if(vertex in _vertices) throw GraphException.vertexAlreadyExists(vertex)
        _vertices += vertex to isRoot
        return vertex
    }

    override fun removeVertex(vertex: V) {
        if(vertex !in _vertices)
            throw GraphException.vertexNotFound(vertex)

        _existing[vertex]?.forEach { edge ->
            _edges.remove(edge)
        }
        _existing.remove(vertex)

        _edges.filter { (_, v) -> v.second == vertex }.forEach { (k, v) ->
            _edges.remove(k)
            _existing[v.first]?.remove(k)
        }

        _vertices.remove(vertex)
    }

    override fun connect(from: V, to: V, edge: E): E {
        if(from !in _vertices) throw GraphException.vertexNotFound(from)
        if(to !in _vertices) throw GraphException.vertexNotFound(to)
        if(edge in _edges) throw GraphException.edgeAlreadyExists(edge)

        if(_existing[from]?.contains(edge) == true)
            throw GraphException.edgeBetweenAlreadyExists(from, to)

        _edges[edge] = Pair(from, to)
        _existing.getOrPut(from) { mutableSetOf() } += edge

        return edge
    }

    override fun disconnect(from: V, to: V) {
        val edge = _existing[from]?.firstOrNull { edge -> _edges[edge]!!.second == to }
            ?: throw GraphException.noEdgeFound(from, to)
        _edges.remove(edge)
        _existing[from]?.remove(edge)
        if (_existing[from]?.isEmpty() == true) { _existing.remove(to) }
    }

    override fun removeEdge(edge: E) {
        if(edge !in _edges) throw GraphException.edgeNotFound(edge)

        val (from, to) = _edges.remove(edge)!!
        _existing[from]?.remove(edge)
        if (_existing[from]?.isEmpty() == true) { _existing.remove(from) }
    }

    /**
     * Returns an immutable view of this graph.
     *
     * Further modifications to the original graph will be reflected in the immutable view.
     *
     * This operations is very cheap, as it does not involve any copying of data.
     *
     * @return An immutable view of this graph
     */
    fun immutable(): IGraph<V, E> = BaseGraphImmutable()

    override fun successors(vertex: V): Map<V, E> =
        _existing[vertex]?.associate { edge -> _edges[edge]!!.second to edge } ?: emptyMap()
}























