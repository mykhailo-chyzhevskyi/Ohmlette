package ua.chyzhevskyi.ohmlette

import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.Executor
import ua.chyzhevskyi.ohmlette.datasheets.health.domain.*
import ua.chyzhevskyi.ohmlette.datasheets.health.data.*
import ua.chyzhevskyi.ohmlette.datasheets.health.presentation.*

class HealthControllerTest {
    private class Queue : Executor {
        val tasks=ArrayDeque<Runnable>()
        override fun execute(command: Runnable) { tasks.add(command) }
        fun run() { tasks.removeFirst().run() }
    }
    @Test fun idleLoadingSuccessWithoutNetwork() {
        val worker=Queue();val main=Queue();val fake=FakeHealthRepository()
        val controller=HealthController(CheckHealth(fake),worker,main)
        assertEquals(HealthUiState.Idle,controller.state)
        controller.check("http://localhost")
        assertTrue(controller.state is HealthUiState.Loading);assertTrue(fake.calls.isEmpty())
        worker.run();assertTrue(controller.state is HealthUiState.Loading)
        main.run();assertEquals(HealthUiState.Success("http://localhost",ServerHealth("fake-model")),controller.state)
    }
    @Test fun failureStateHasCategoryOnly() {
        val worker=Queue();val main=Queue()
        val controller=HealthController(CheckHealth(FakeHealthRepository(HealthResult.Failure(HealthFailure.Timeout))),worker,main)
        controller.check("http://localhost");worker.run();main.run()
        assertEquals(HealthUiState.Error("http://localhost",HealthFailure.Timeout),controller.state)
    }
    @Test fun duplicateClicksDoNotQueueAnotherRequest() {
        val worker=Queue();val controller=HealthController(CheckHealth(FakeHealthRepository()),worker,Queue())
        controller.check("http://localhost");controller.check("http://localhost")
        assertEquals(1,worker.tasks.size)
    }
    @Test fun changedInputDiscardsOldCompletion() {
        val worker=Queue();val main=Queue();val controller=HealthController(CheckHealth(FakeHealthRepository()),worker,main)
        controller.check("http://old");controller.endpointChanged("http://new");worker.run();main.run()
        assertEquals(HealthUiState.Idle,controller.state)
    }
    @Test fun closedControllerCannotDeliverOldResult() {
        val worker=Queue();val main=Queue();val controller=HealthController(CheckHealth(FakeHealthRepository()),worker,main)
        controller.check("http://localhost");controller.close();worker.run();main.run()
        assertTrue(controller.state is HealthUiState.Loading)
    }
    @Test fun everyErrorHasSafeUiMessage() {
        for(reason in HealthFailure.entries) {
            val text=healthErrorMessage(reason)
            assertTrue(text.startsWith("Backend недоступний"));assertFalse(text.contains("Exception"))
        }
    }
}
