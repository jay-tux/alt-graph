package com.jaytux.altgraph.core

/**
 * A simple, immutable graph interface.
 *
 * The graph is directed, and may contain cycles (including self-loops). However, it may not contain parallel edges.
 *
 * The supported operations are:
 * - Querying for vertices and edges;
 * - Querying for graph roots (these do not have to be roots in the traditional sense, but can be any vertex that
 * should be treated as a root for layout purposes);
 * - Querying for successors and predecessors of a vertex;
 * - Querying for the edge between two vertices, if it exists.
 *
 * Importantly, each vertex (`V`) and edge (`E`) should be unique in the graph. Edges should not encode any incidence
 * information (i.e. their endpoints), but should be distinct objects.
 *
 * Mutable graphs should implement [IMutableGraph], which extends this interface with mutation operations.
 *
 * @param V the type of vertices in the graph
 * @param E the type of edges in the graph
 * @see IMutableGraph
 * @see BaseGraph
 */
interface IGraph<V, E> {
    /**
     * Gets all the vertices in the graph.
     *
     * @return a set of all vertices in the graph
     */
    fun vertices(): Set<V>

    /**
     * Gets all the edges in the graph, along with their endpoints.
     *
     * @return a map from edges to their endpoints (as pairs (from, to))
     */
    fun edges(): Map<E, Pair<V, V>>

    /**
     * Gets all the root vertices in the graph.
     *
     * @return a set of all root vertices in the graph
     */
    fun roots(): Set<V>

    /**
     * Gets the successors of a given vertex, along with the connecting edges.
     *
     * A default implementation is provided in the [IGraph] interface, but may be overridden for efficiency.
     *
     * @param vertex the vertex whose successors are to be found
     * @return a map from successor vertices to their outgoing edges
     * @see predecessors
     */
    fun successors(vertex: V): Map<V, E> =
        edges().filter { it.value.first == vertex }
            .map { (edge, pair) -> pair.second to edge }.toMap()

    /**
     * Gets the predecessors of a given vertex, along with the connecting edges.
     *
     * A default implementation is provided in the [IGraph] interface, but may be overridden for efficiency.
     *
     * @param vertex the vertex whose predecessors are to be found
     * @return a map from predecessor vertices to their incoming edges
     * @see successors
     */
    fun predecessors(vertex: V): Map<V, E> =
        edges().filter { it.value.second == vertex }
            .map { (edge, pair) -> pair.first to edge }.toMap()

    /**
     * Checks whether an edge exists between two vertices, and returns it if so.
     *
     * A default implementation is provided in the [IGraph] interface, but may be overridden for efficiency.
     *
     * @param x the starting vertex
     * @param y the ending vertex
     * @return the edge from `x` to `y`, or `null` if no such edge exists
     */
    fun xToY(x: V, y: V): E? = edges().entries.firstOrNull { it.value == x to y }?.key
}

/**
 * A simple, mutable graph interface, extending [IGraph].
 *
 * In addition to the operations provided by [IGraph], mutable graphs support:
 * - Adding and removing vertices;
 * - Connecting and disconnecting vertices with edges.
 *
 * The same restrictions apply as for [IGraph]: the graph is directed, can contain cycles (including self-loops), can't
 * contain parallel edges, and vertex (`V`) and edge (`E`) objects should be unique in the graph.
 *
 * Immutable graphs should implement [IGraph].
 *
 * @param V the type of vertices in the graph
 * @param E the type of edges in the graph
 * @see IGraph
 * @see BaseGraph
 */
interface IMutableGraph<V, E> : IGraph<V, E> {
    /**
     * Adds a vertex to the graph.
     *
     * @param vertex the vertex to add
     * @param isRoot whether the vertex should be considered a root (by default, `false`)
     * @return the added vertex
     * @throws GraphException if the vertex already exists in the graph
     */
    fun addVertex(vertex: V, isRoot: Boolean = false): V

    /**
     * Removes a vertex from the graph.
     *
     * If the vertex has any incident edges (i.e. incoming or outgoing edges), they are also removed.
     *
     * @param vertex the vertex to remove
     * @throws GraphException if the vertex does not exist in the graph
     */
    fun removeVertex(vertex: V)

    /**
     * Connects two vertices with an edge.
     *
     * @param from the starting vertex
     * @param to the ending vertex
     * @param edge the edge to add between `from` and `to`
     * @return the added edge
     * @throws GraphException if either vertex does not exist in the graph, if the edge already exists in the graph,
     * or if there is already an edge between `from` and `to`.
     */
    fun connect(from: V, to: V, edge: E): E

    /**
     * Disconnects two vertices by removing the edge between them.
     *
     * @param from the starting vertex
     * @param to the ending vertex
     * @throws GraphException if there is no edge between `from` and `to`
     */
    fun disconnect(from: V, to: V)

    /**
     * Removes an edge from the graph.
     *
     * @param edge the edge to remove
     * @throws GraphException if the edge does not exist in the graph
     */
    fun removeEdge(edge: E)
}

/**
 * Exception thrown when a graph operation fails.
 *
 * @param message the exception message
 */
class GraphException(message: String) : RuntimeException(message) {
    companion object {
        /**
         * Constructs a [GraphException] indicating that a vertex already exists in the graph.
         *
         * @param V the type of vertices in the graph
         * @param vertex the vertex that already exists
         * @return a [GraphException] with an appropriate message
         */
        fun <V> vertexAlreadyExists(vertex: V) =
            GraphException("Vertex '$vertex' already exists in this graph.")

        /**
         * Constructs a [GraphException] indicating that an edge already exists in the graph.
         *
         * @param E the type of edges in the graph
         * @param edge the edge that already exists
         * @return a [GraphException] with an appropriate message
         */
        fun <E> edgeAlreadyExists(edge: E) =
            GraphException("Edge '$edge' already exists in this graph.")

        /**
         * Constructs a [GraphException] indicating that an edge already exists between two vertices in the graph.
         *
         * @param V the type of vertices in the graph
         * @param from the starting vertex
         * @param to the ending vertex
         * @return a [GraphException] with an appropriate message
         */
        fun <V> edgeBetweenAlreadyExists(from: V, to: V) =
            GraphException("Edge from '$from' to '$to' already exists in this graph.")

        /**
         * Constructs a [GraphException] indicating that a vertex was not found in the graph.
         *
         * @param V the type of vertices in the graph
         * @param vertex the vertex that was not found
         * @return a [GraphException] with an appropriate message
         */
        fun <V> vertexNotFound(vertex: V) =
            GraphException("Vertex '$vertex' not found in this graph.")

        /**
         * Constructs a [GraphException] indicating that no edge was found between two vertices in the graph.
         *
         * @param V the type of vertices in the graph
         * @param from the starting vertex
         * @param to the ending vertex
         * @return a [GraphException] with an appropriate message
         */
        fun <V> noEdgeFound(from: V, to: V) =
            GraphException("No edge found from '$from' to '$to' in this graph.")

        /**
         * Constructs a [GraphException] indicating that an edge was not found in the graph.
         *
         * @param E the type of edges in the graph
         * @param edge the edge that was not found
         * @return a [GraphException] with an appropriate message
         */
        fun <E> edgeNotFound(edge: E) =
            GraphException("Edge '$edge' not found in this graph.")
    }
}