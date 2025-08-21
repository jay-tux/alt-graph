package com.jaytux.altgraph.layout

import com.jaytux.altgraph.core.IGraph

interface ILayout<V, E, P : IPoint<P>, S : ISize<S>> {
    fun graph(): IGraph<V, E>
    fun setGraph(graph: IGraph<V, E>)
    fun compute()
    fun location(vertex: V): P
    fun freezeAt(vertex: V, point: P)
    fun unfreeze(vertex: V)
    fun boundingBox(): S
}