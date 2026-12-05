package com.yn.bilisearchunlock

import java.util.ArrayDeque

internal object SearchRequestScope {
    private val decisions = ThreadLocal<ArrayDeque<Boolean>>()

    fun enter(rewrite: Boolean = true) {
        val stack = decisions.get() ?: ArrayDeque<Boolean>().also(decisions::set)
        stack.addLast(rewrite)
    }

    fun leave() {
        val stack = checkNotNull(decisions.get()) { "No search request scope to leave" }
        stack.removeLast()
        if (stack.isEmpty()) decisions.remove()
    }

    fun current(): Boolean? = decisions.get()?.peekLast()
}
