package com.jaytux.altgraph.layout

interface ISize<S : ISize<S>> {
    fun width(): Float
    fun height(): Float
    fun copy(width: Float, height: Float): S
}

interface IPoint<P : IPoint<P>> {
    fun x(): Float
    fun y(): Float
    fun copy(x: Float, y: Float): P
}