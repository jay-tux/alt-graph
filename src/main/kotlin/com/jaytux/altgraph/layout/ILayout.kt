package com.jaytux.altgraph.layout

import com.jaytux.altgraph.core.IGraph

interface ILayout<V, E> {
    fun graph(): IGraph<V, E>
    fun setGraph(graph: IGraph<V, E>)
    fun compute()
    fun location(vertex: V): GPoint
    fun freezeAt(vertex: V, point: GPoint)
    fun unfreeze(vertex: V)
    fun boundingBox(): GSize
}