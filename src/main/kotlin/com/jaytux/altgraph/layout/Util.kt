package com.jaytux.altgraph.layout

fun <T> List<T>.permutations(): Sequence<List<T>> = sequence {
    if(isEmpty()) yield(emptyList())
    else {
        for(i in indices) {
            val elem = this@permutations[i]
            for(perm in (this@permutations - elem).permutations()) {
                yield(listOf(elem) + perm)
            }
        }
    }
}