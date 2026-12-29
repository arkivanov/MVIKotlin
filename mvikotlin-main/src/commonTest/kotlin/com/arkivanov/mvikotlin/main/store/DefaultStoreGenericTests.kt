package com.arkivanov.mvikotlin.main.store

import com.arkivanov.mvikotlin.core.rx.observer
import com.arkivanov.mvikotlin.core.store.Bootstrapper
import com.arkivanov.mvikotlin.core.store.Executor
import com.arkivanov.mvikotlin.core.test.internal.StoreGenericTests
import com.arkivanov.mvikotlin.core.test.internal.TestBootstrapper
import com.arkivanov.mvikotlin.core.test.internal.TestExecutor
import com.arkivanov.mvikotlin.core.test.internal.reducer
import com.arkivanov.mvikotlin.core.utils.isAssertOnMainThreadEnabled
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame
import kotlin.test.assertTrue

class DefaultStoreGenericTests : StoreGenericTests(
    storeFactory = { initialState, bootstrapper, executorFactory, reducer ->
        DefaultStore(
            initialState = initialState,
            bootstrapper = bootstrapper,
            executor = executorFactory(),
            reducer = reducer
        )
    }
) {

    @BeforeTest
    fun before() {
        isAssertOnMainThreadEnabled = false
    }

    @AfterTest
    fun after() {
        isAssertOnMainThreadEnabled = true
    }

    @Test
    fun ignores_messages_after_dispose_inside_state_observer() {
        val executor = TestExecutor()
        val store =
            DefaultStoreFactory().create(
                initialState = "initial",
                executorFactory = { executor },
                reducer = reducer { it }
            )
        var disposed = false

        store.states(observer(onNext = {
            store.dispose()
            disposed = store.isDisposed
            executor.dispatch("late")
        }))

        assertEquals("initial", store.state)
        assertTrue(disposed)
    }

    @Test
    fun delivers_queued_completion_when_disposal_throws_in_state_observer() {
        val failure = IllegalStateException("bootstrapper")
        val bootstrapper = object : Bootstrapper<String> by TestBootstrapper() {
            override fun dispose() = throw failure
        }
        val store =
            DefaultStoreFactory().create(
                initialState = "initial",
                bootstrapper = bootstrapper,
                executorFactory = { TestExecutor() },
                reducer = reducer { it }
            )
        val completed = mutableListOf<String>()

        val thrown = assertFailsWith<IllegalStateException> {
            store.states(observer(onNext = { store.dispose() }, onComplete = { completed += "first" }))
        }
        store.states(observer(onComplete = { completed += "late" }))

        assertSame(failure, thrown)
        assertEquals(listOf("first", "late"), completed)
    }

    @Test
    fun completes_state_and_labels_when_component_disposal_fails() {
        val failure = IllegalStateException("bootstrapper")
        val calls = mutableListOf<String>()
        val bootstrapper = object : Bootstrapper<String> by TestBootstrapper() {
            override fun dispose() {
                calls += "bootstrapper"
                throw failure
            }
        }
        val executor = object : Executor<String, String, String, String, String> by TestExecutor() {
            override fun dispose() {
                calls += "executor"
                error("executor")
            }
        }
        val store =
            DefaultStoreFactory().create(
                initialState = "initial",
                bootstrapper = bootstrapper,
                executorFactory = { executor },
                reducer = reducer { it }
            )
        store.states(observer(onComplete = { calls += "states" }))
        store.labels(observer(onComplete = { calls += "labels" }))

        assertSame(failure, assertFailsWith<IllegalStateException> { store.dispose() })
        store.dispose()

        assertTrue(store.isDisposed)
        assertEquals(listOf("bootstrapper", "executor", "states", "labels"), calls)
    }
}
