package com.jaytux.altgraph.swing

import java.awt.Graphics2D
import java.awt.Point

interface IDrawable {
    fun draw(graphics: Graphics2D)
}

fun interface IVertexRenderer<V> {
    data class RenderData(
        val drawer: IDrawable,
        val arrowTarget: Point,
        val arrowTargetOffset: Float
    )
    fun getDrawable(v: V): RenderData
}

fun interface IEdgeRenderer<E> {
    fun drawEdge(g: Graphics2D, from: Point, to: Point, meta: E, offsetFrom: Float, offsetTo: Float)
}