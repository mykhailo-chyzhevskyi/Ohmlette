package ua.chyzhevskyi.ohmlette.datasheets.health

import android.os.Handler
import android.os.Looper
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import ua.chyzhevskyi.ohmlette.datasheets.health.data.RealHealthRepository
import ua.chyzhevskyi.ohmlette.datasheets.health.domain.*
import ua.chyzhevskyi.ohmlette.datasheets.health.presentation.HealthViewModel

/** The only real/fake selection point. No HTTP construction in health UI or ViewModel. */
object HealthComposition {
    fun factory(repository: HealthRepository = RealHealthRepository()): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass == HealthViewModel::class.java)
            val worker=Executors.newSingleThreadExecutor()
            val handler=Handler(Looper.getMainLooper())
            @Suppress("UNCHECKED_CAST")
            return HealthViewModel(CheckHealth(repository),worker,Executor {handler.post(it)}) {worker.shutdown()} as T
        }
    }
}
