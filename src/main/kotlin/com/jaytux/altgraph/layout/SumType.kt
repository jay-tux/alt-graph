package com.jaytux.altgraph.layout

/**
 * A sum type (aka tagged union, variant, discriminated union) of two types.
 *
 * At any time, a SumType holds either a `T1` or a `T2` value.
 *
 * @param T1 the first type
 * @param T2 the second type
 */
sealed class SumType<out T1, out T2> {
    /**
     * The first alternative of the sum type.
     *
     * This class overrides both [equals] and [hashCode] to refer through to the contained value.
     * Specifically, equality is defined such that only the following hold:
     * - `SumT1(x) == SumT1(y)` if and only if `x == y`; or
     * - `SumT1(x) == y` if and only if `x == y`.
     *
     * @param T1 the type of the value
     * @property value the value
     */
    class SumT1<out T1>(val value: T1) : SumType<T1, Nothing>() {
        override fun equals(other: Any?): Boolean =
            (other is SumT1<*> && value == other.value) //|| value == other
        override fun hashCode(): Int = value.hashCode()
    }

    /**
     * The second alternative of the sum type.
     *
     * This class overrides both [equals] and [hashCode] to refer through to the contained value.
     * Specifically, equality is defined such that only the following hold:
     * - `SumT2(x) == SumT2(y)` if and only if `x == y`; or
     * - `SumT2(x) == y` if and only if `x == y`.
     *
     * @param T2 the type of the value
     * @property value the value
     */
    class SumT2<out T2>(val value: T2) : SumType<Nothing, T2>() {
        override fun equals(other: Any?): Boolean =
            (other is SumT2<*> && value == other.value) //|| value == other
        override fun hashCode(): Int = value.hashCode()
    }

    /**
     * Pattern matches on the sum type.
     *
     * If the sum type holds a `T1`, invokes [onT1] with the contained value and returns its result.
     * Otherwise, invokes [onT2] with the contained value and returns its result.
     *
     * @param R the return type of the pattern match
     * @param onT1 the function to invoke if the sum type holds a `T1`
     * @param onT2 the function to invoke if the sum type holds a `T2`
     * @return the result of invoking either [onT1] or [onT2]
     */
    fun <R> fold(onT1: (T1) -> R, onT2: (T2) -> R): R = when(this) {
        is SumT1 -> onT1(value)
        is SumT2 -> onT2(value)
    }

    /**
     * Gets the contained value as a `T1`, or throws if the sum type holds a `T2`.
     */
    val asT1: T1
        get() = fold({ it }) { throw IllegalStateException("Not a T1: $this") }

    /**
     * Gets the contained value as a `T2`, or throws if the sum type holds a `T1`.
     */
    val asT2: T2
        get() = fold({ throw IllegalStateException("Not a T2: $this") }) { it }

    override fun toString(): String = fold({ it.toString() }) { it.toString() }

    companion object {
        /**
         * Constructs a [SumType] holding a `T1`.
         *
         * @receiver the value to hold
         * @return a [SumType] holding the receiver as a `T1`
         */
        fun <T> T.sum1(): SumType<T, Nothing> = SumT1(this)
        /**
         * Constructs a [SumType] holding a `T2`.
         *
         * @receiver the value to hold
         * @return a [SumType] holding the receiver as a `T2`
         */
        fun <T> T.sum2(): SumType<Nothing, T> = SumT2(this)
    }
}