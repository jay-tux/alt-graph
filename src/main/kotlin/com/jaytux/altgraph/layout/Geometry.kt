package com.jaytux.altgraph.layout

/**
 * A simple 2D size.
 *
 * This class is intentionally kept simple to easily allow wrapping library-specific size classes.
 *
 * @property width the width
 * @property height the height
 */
data class GSize(var width: Float, var height: Float)

/**
 * A simple 2D point.
 *
 * This class is intentionally kept simple to easily allow wrapping library-specific point classes.
 *
 * @property x the x coordinate
 * @property y the y coordinate
 */
data class GPoint(var x: Float, var y: Float) {
    /**
     * Adds two points component-wise.
     *
     * @param other the other point to add
     * @return a new point representing the sum of this point and [other]
     */
    operator fun plus(other: GPoint): GPoint = GPoint(x + other.x, y + other.y)
}