package com.jaytux.altgraph.swing

import java.awt.Color
import java.awt.Graphics2D
import java.awt.Point
import java.awt.Polygon
import java.awt.geom.QuadCurve2D
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class QuadraticEdge<E>(
    var delta: Float = 0.2f,
    var arrowLen: Int = 10,
    var color: (E) -> Color = { Color.BLACK },
    var arrowAngle: Double = Math.PI / 6.0
) : IEdgeRenderer<E> {
    override fun drawEdge(g: Graphics2D, from: Point, to: Point, meta: E, offsetFrom: Float, offsetTo: Float) {
        val g2 = g.create() as Graphics2D
        g2.color = color(meta)

        val len = from.distance(to).toFloat()
        val xLen = delta * len

        val fx = from.x.toFloat(); val fy = from.y.toFloat()
        val tx = to.x.toFloat(); val ty = to.y.toFloat()

        val midX = (fx + tx) / 2
        val midY = (fy + ty) / 2


        val x1 = tx - midX; val y1 = ty - midY
        val fac = xLen / sqrt(x1 * x1 + y1 * y1)

        val cx = (midX + y1 * fac)
        val cy = (midY - x1 * fac)

        val dx1 = cx - fx; val dy1 = cy - fy; val d1fac = offsetFrom / sqrt(dx1 * dx1 + dy1 * dy1)
        val dx2 = tx - cx; val dy2 = ty - cy; val d2fac = offsetTo / sqrt(dx2 * dx2 + dy2 * dy2)

        val x1_ = fx + dx1 * d1fac; val y1_ = fy + dy1 * d1fac
        val x2_ = tx - dx2 * d2fac; val y2_ = ty - dy2 * d2fac
        val curve = QuadCurve2D.Float(
            x1_, y1_,
            cx, cy,
            x2_, y2_
        )
        g2.draw(curve)

        // draw arrowhead at the end of the curve
        val angle = atan2(y2_ - cy, x2_ - cx)
        val arrowX1 = x2_ - arrowLen * cos(angle - arrowAngle).toFloat()
        val arrowY1 = y2_ - arrowLen * sin(angle - arrowAngle).toFloat()
        val arrowX2 = x2_ - arrowLen * cos(angle + arrowAngle).toFloat()
        val arrowY2 = y2_ - arrowLen * sin(angle + arrowAngle).toFloat()
        val arrowHead = Polygon(
            intArrayOf(x2_.toInt(), arrowX1.toInt(), arrowX2.toInt()),
            intArrayOf(y2_.toInt(), arrowY1.toInt(), arrowY2.toInt()),
            3
        )
        g2.fill(arrowHead)
    }
}

fun <E> defaultEdgeRenderer(): IEdgeRenderer<E> = QuadraticEdge()