package io.github.mikhuov.expenses

import android.app.Application
import android.content.pm.ApplicationInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.mikhuov.expenses.core.session.KeystoreSessionStore
import io.github.mikhuov.expenses.features.app.AppGraph
import io.github.mikhuov.expenses.features.app.FakeOptions
import java.util.Locale

private const val EXTRA_FAKE_SIGNED_IN_EMAIL = "fakeSignedInEmail"
private const val EXTRA_FAKE_BACKEND = "fakeBackend"

class ExpensesApplication : Application() {
    private var createdGraph: AppGraph? = null

    fun appGraph(fakeOptions: FakeOptions): AppGraph =
        createdGraph ?: AppGraph(Locale.getDefault().language, fakeOptions, KeystoreSessionStore(this)).also { createdGraph = it }
}

class MainActivity : ComponentActivity() {
    private var appGraph: AppGraph? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val graph = (application as ExpensesApplication).appGraph(fakeOptions())
        appGraph = graph
        setContent { ExpensesRoot(graph) }
    }

    override fun onStart() {
        super.onStart()
        appGraph?.onForegroundChanged(true)
    }

    override fun onStop() {
        appGraph?.onForegroundChanged(false)
        super.onStop()
    }

    private fun fakeOptions(): FakeOptions {
        val isDebuggable = (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        if (!isDebuggable) return FakeOptions()
        return FakeOptions(
            signedInEmail = intent.getStringExtra(EXTRA_FAKE_SIGNED_IN_EMAIL),
            forceFake = intent.getBooleanExtra(EXTRA_FAKE_BACKEND, false),
        )
    }
}
