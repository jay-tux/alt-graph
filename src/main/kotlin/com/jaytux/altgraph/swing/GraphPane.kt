package com.jaytux.altgraph.swing

import com.jaytux.altgraph.core.IGraph
import com.jaytux.altgraph.layout.ILayout
import java.awt.Graphics
import java.awt.Graphics2D
import java.awt.Point
import java.awt.event.MouseEvent
import java.awt.event.MouseMotionListener
import java.awt.geom.AffineTransform
import javax.swing.JPanel

class GraphPane<V, E>(
    val graph: IGraph<V, E>,
    layout: (GraphPane<V, E>, IGraph<V, E>) -> ILayout<V, E>
) : JPanel()
{
    private val _delta = AffineTransform()
    private var _zoom = 1.0
    private var _panX = 0.0
    private var _panY = 0.0

    private val _layout: ILayout<V, E>
    private var _renderer: IVertexRenderer<V> = defaultRenderer()
    private var _edgeRenderer: IEdgeRenderer<E> = defaultEdgeRenderer()
    private val _vertices = mutableMapOf<V, IVertexRenderer.RenderData>()

    init {
        this.layout = null
        _delta.setToIdentity()
        _layout = layout(this, graph)

        addMouseWheelListener { event ->
            val delta = event.preciseWheelRotation
            if(delta < 0) {
                _zoom *= 1.1
            } else {
                _zoom /= 1.1
            }
            transform()
        }

        addMouseMotionListener(object : MouseMotionListener {
            var last: Point? = null

            override fun mouseDragged(e: MouseEvent?) {
                e?.let {
                    last?.let {
                        val dx = e.x - it.x
                        val dy = e.y - it.y
                        _panX += dx
                        _panY += dy
                        transform()
                    }

                    last = Point(e.x, e.y)
                }
            }

            override fun mouseMoved(e: MouseEvent?) {
                e?.let { last = it.point }
            }
        })
    }

    private fun transform() {
        _delta.setToIdentity()
        _delta.translate(_panX, _panY)
        _delta.scale(_zoom, _zoom)
        repaint()
    }

    fun relayout() {
        _layout.compute()
        repaint()
    }

    fun getComponentFor(v: V): IDrawable =
        getRenderDataFor(v).drawer

    fun getRenderDataFor(v: V): IVertexRenderer.RenderData =
        _vertices.getOrPut(v) { _renderer.getDrawable(v) }

    fun setRenderer(renderer: IVertexRenderer<V>) {
        _renderer = renderer
        _vertices.clear()
        repaint()
    }

    fun setEdgeRenderer(renderer: IEdgeRenderer<E>) {
        _edgeRenderer = renderer
        repaint()
    }

    fun resetComponents() {
        _vertices.clear()
        repaint()
    }

    override fun paintComponent(g: Graphics?) {
        super.paintComponent(g)
        if(g == null) return

        val g2 = g.create() as Graphics2D
        g2.transform = _delta
        graph.vertices().forEach { v -> getRenderDataFor(v) } // ensure all vertices are rendered
        _vertices.forEach { (v, c) ->
            if(v !in graph.vertices()) return@forEach
            val pos = _layout.location(v).swing()

            val g3 = g2.create() as Graphics2D
            g3.translate(pos.x, pos.y)
            c.drawer.draw(g3)
            g3.dispose()
        }

        graph.edges().forEach { (e, vv) ->
            val first = getRenderDataFor(vv.first)
            val second = getRenderDataFor(vv.second)
            val from = _layout.location(vv.first) + first.arrowTarget.graph()
            val to = _layout.location(vv.second) + second.arrowTarget.graph()

            _edgeRenderer.drawEdge(g2,
                from.swing(),
                to.swing(),
            e, first.arrowTargetOffset, second.arrowTargetOffset)
        }

        g2.dispose()
    }
}