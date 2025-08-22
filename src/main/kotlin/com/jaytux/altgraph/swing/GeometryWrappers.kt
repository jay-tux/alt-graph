package com.jaytux.altgraph.swing

import com.jaytux.altgraph.layout.GPoint
import com.jaytux.altgraph.layout.GSize
import java.awt.Dimension
import java.awt.Point

fun GSize.swing() = Dimension(width.toInt(), height.toInt())
fun GPoint.swing() = Point(x.toInt(), y.toInt())

fun Dimension.graph() = GSize(width.toFloat(), height.toFloat())
fun Point.graph() = GPoint(x.toFloat(), y.toFloat())