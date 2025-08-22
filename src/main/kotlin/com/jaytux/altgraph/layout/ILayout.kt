package com.jaytux.altgraph.layout

import com.jaytux.altgraph.core.IGraph

/**
 * A layout algorithm for graphs.
 *
 * The layout algorithm is responsible for positioning vertices in 2D space.
 *
 * The layout algorithm should cache the results of the (expensive) [compute] operation, such that the [location] and
 * [boundingBox] operation can be performed efficiently.
 * However, it is not required to invalidate the cache when [setGraph] or other mutating operations are called.
 *
 * @param V the vertex type
 * @param E the edge type
 */
interface ILayout<V, E> {
    /**
     * Gets the graph to layout.
     *
     * @return the graph
     */
    fun graph(): IGraph<V, E>

    /**
     * Sets the graph to layout.
     *
     * @param graph the graph
     */
    fun setGraph(graph: IGraph<V, E>)

    /**
     * Computes the layout.
     *
     * The computation results should be cached for future calls to [location] and [boundingBox].
     */
    fun compute()

    /**
     * Gets the location of a vertex.
     *
     * If the layout has not been computed yet, this should invoke [compute].
     * However, if the layout has been computed, this should return the cached location.
     */
    fun location(vertex: V): GPoint

    /**
     * Freezes a vertex at a specific point.
     *
     * Not all layout algorithms support freezing vertices; check the documentation of the specific implementation.
     * Additionally, the algorithms that support freezing may restrict which vertices can be frozen, or put restrictions
     * on the position of frozen vertices.
     *
     * A frozen vertex will not be moved by subsequent calls to [compute] until it is unfrozen.
     *
     * @param vertex the vertex to freeze
     * @param point the point to freeze the vertex at
     */
    fun freezeAt(vertex: V, point: GPoint)

    /**
     * Unfreezes a vertex, allowing it to be moved by subsequent calls to [compute].
     *
     * If an implementation does not support freezing vertices, this method should do nothing.
     *
     * @param vertex the vertex to unfreeze
     */
    fun unfreeze(vertex: V)

    /**
     * Gets the bounding box of the layout.
     *
     * If the layout has not been computed yet, this should invoke [compute].
     * However, if the layout has been computed, this should return the cached bounding box.
     */
    fun boundingBox(): GSize
}