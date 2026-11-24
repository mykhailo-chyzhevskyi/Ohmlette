package ua.chyzhevskyi.ohmlette.history

import android.app.Instrumentation
import android.os.SystemClock
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import ua.chyzhevskyi.ohmlette.datasheets.health.HealthComposition
import ua.chyzhevskyi.ohmlette.datasheets.health.domain.*
import ua.chyzhevskyi.ohmlette.datasheets.health.data.*
import ua.chyzhevskyi.ohmlette.datasheets.health.presentation.*

class HealthAndroidChecks(private val test: Instrumentation) {
    fun run(): String {
        var passed=0
        fun checkCase(block: () -> Unit) {block();passed++}
        checkCase { check(RealHealthRepository(fetch={"""{"status":"ok","ai":"test"}"""}).check("unused") == HealthResult.Success(ServerHealth("test"))) }
        checkCase { check(RealHealthRepository(fetch={"broken"}).check("unused") == HealthResult.Failure(HealthFailure.InvalidResponse)) }
        checkCase { check(RealHealthRepository(fetch={"""{"status":"down"}"""}).check("unused") == HealthResult.Failure(HealthFailure.InvalidResponse)) }
        checkCase { check(RealHealthRepository(fetch={"""{"status":"ok","ai":123}"""}).check("unused") == HealthResult.Failure(HealthFailure.InvalidResponse)) }
        for(result in listOf(HealthResult.Success(ServerHealth("fake")),HealthResult.Failure(HealthFailure.Network))) checkCase {
            val fake=FakeHealthRepository(result); val store=ViewModelStore()
            lateinit var vm: HealthViewModel
            try {
                test.runOnMainSync {
                    vm=ViewModelProvider(store,HealthComposition.factory(fake))[HealthViewModel::class.java]
                    vm.check("http://not-a-real-host.invalid")
                    check(vm.state is HealthUiState.Loading)
                }
                var state: HealthUiState=HealthUiState.Idle
                val end=SystemClock.uptimeMillis()+15000
                do { SystemClock.sleep(100);test.runOnMainSync {state=vm.state} } while(state is HealthUiState.Loading && SystemClock.uptimeMillis()<end)
                check(if(result is HealthResult.Success) state is HealthUiState.Success else state is HealthUiState.Error)
                check(fake.calls.size==1)
            } finally {test.runOnMainSync {store.clear()}}
        }
        return "PASS $passed health Android checks: real JSON mapper and injected fake ViewModel success/error; no HTTP"
    }
}
