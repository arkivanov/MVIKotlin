package com.arkivanov.mvikotlin.main.store

import com.arkivanov.mvikotlin.core.rx.observer
import com.arkivanov.mvikotlin.core.test.internal.StoreGenericTests
import com.arkivanov.mvikotlin.core.test.internal.TestExecutor
import com.arkivanov.mvikotlin.core.test.internal.reducer
import com.arkivanov.mvikotlin.core.utils.isAssertOnMainThreadEnabled
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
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
}
