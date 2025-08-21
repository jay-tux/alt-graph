package com.jaytux.altgraph.swing

import com.jaytux.altgraph.layout.IPoint
import com.jaytux.altgraph.layout.ISize
import java.awt.Dimension
import java.awt.Point

class GSize(val size: Dimension) : ISize<GSize> {
    override fun width(): Float = size.width.toFloat()
    override fun height(): Float = size.height.toFloat()
    override fun copy(width: Float, height: Float): GSize =
        GSize(Dimension(width.toInt(), height.toInt()))

    override fun hashCode(): Int = size.hashCode()
    override fun equals(other: Any?): Boolean = other is GSize && size == other.size
    override fun toString(): String = "$size"
}

class GPoint(val point: Point) : IPoint<GPoint> {
    override fun x(): Float = point.x.toFloat()
    override fun y(): Float = point.y.toFloat()
    override fun copy(x: Float, y: Float): GPoint =
        GPoint(Point(x.toInt(), y.toInt()))

    override fun hashCode(): Int = point.hashCode()
    override fun equals(other: Any?): Boolean =
        other is GPoint && point == other.point
    override fun toString(): String = "$point"
}