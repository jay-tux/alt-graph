package com.jaytux.altgraph.layout

sealed class SumType<out T1, out T2> {
    class SumT1<out T1>(val value: T1) : SumType<T1, Nothing>() {
        override fun equals(other: Any?): Boolean =
            other is SumT1<*> && value == other.value
        override fun hashCode(): Int = value.hashCode()
    }

    class SumT2<out T2>(val value: T2) : SumType<Nothing, T2>() {
        override fun equals(other: Any?): Boolean =
            other is SumT2<*> && value == other.value
        override fun hashCode(): Int = value.hashCode()
    }

    fun <R> fold(onT1: (T1) -> R, onT2: (T2) -> R): R = when(this) {
        is SumT1 -> onT1(value)
        is SumT2 -> onT2(value)
    }

    companion object {
        fun <T> T.sum1(): SumType<T, Nothing> = SumT1(this)
        fun <T> T.sum2(): SumType<Nothing, T> = SumT2(this)
    }
}