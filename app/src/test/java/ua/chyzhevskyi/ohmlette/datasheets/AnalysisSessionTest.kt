package ua.chyzhevskyi.ohmlette.datasheets

import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class AnalysisSessionTest {
    @Test fun admissionRejectsDuplicateUntilCompletion() {
        val gate=AnalysisGate()
        assertTrue(gate.tryStart())
        assertFalse(gate.tryStart()) // Same process, another screen instance.
        gate.finish()
        assertTrue(gate.tryStart()) // A failure or success permits deliberate retry.
    }
    @Test fun concurrentAdmissionStartsOnlyOneRequest() {
        val gate=AnalysisGate()
        val workers=Executors.newFixedThreadPool(4)
        val ready=CountDownLatch(4)
        val start=CountDownLatch(1)
        val done=CountDownLatch(4)
        val accepted=AtomicInteger()
        try {
            repeat(4) {workers.execute {ready.countDown();start.await();if(gate.tryStart()) accepted.incrementAndGet();done.countDown()}}
            assertTrue(ready.await(2,TimeUnit.SECONDS));start.countDown()
            assertTrue(done.await(2,TimeUnit.SECONDS))
            assertEquals(1,accepted.get())
        } finally {start.countDown();workers.shutdownNow()}
    }
    @Test fun invalidSourceAndServerExplainDisabledAction() {
        assertNotNull(analysisInputIssue("localhost:8000","PART",false,"",true))
        assertNotNull(analysisInputIssue("https://server.test","",false,"",true))
        assertNotNull(analysisInputIssue("https://server.test","PART",false,"",false))
        assertNotNull(analysisInputIssue("https://server.test","PART",true,"example.com/a.pdf",false))
        assertNotNull(analysisInputIssue("https://user:secret@server.test","PART",false,"",true))
        assertNull(analysisInputIssue("http://10.0.2.2:8000","PART",false,"",true))
        assertNull(analysisInputIssue("https://server.test","PART",true,"https://vendor.test/a.pdf?download=1",false))
    }
}
