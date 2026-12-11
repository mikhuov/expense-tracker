package io.github.mikhuov.expenses

import android.app.Application
import android.content.pm.ApplicationInfo
import android.net.ConnectivityManager
import android.net.Network
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.mikhuov.expenses.core.offline.FileLocalStore
import io.github.mikhuov.expenses.core.session.KeystoreSessionStore
import io.github.mikhuov.expenses.features.app.AppGraph
import io.github.mikhuov.expenses.features.app.FakeOptions
import java.util.Locale

private const val EXTRA_FAKE_SIGNED_IN_EMAIL = "fakeSignedInEmail"
private const val EXTRA_FAKE_BACKEND = "fakeBackend"
private const val EXTRA_FAKE_OFFLINE = "fakeOffline"

class ExpensesApplication : Application() {
    private var createdGraph: AppGraph? = null

    fun appGraph(fakeOptions: FakeOptions): AppGraph =
        createdGraph ?: AppGraph(Locale.getDefault().language, fakeOptions, KeystoreSessionStore(this), FileLocalStore(filesDir))
            .also { graph ->
                createdGraph = graph
                watchNetwork(graph)
            }

    private fun watchNetwork(graph: AppGraph) {
        val connectivity = getSystemService(ConnectivityManager::class.java) ?: return
        connectivity.registerDefaultNetworkCallback(
            object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    graph.onNetworkChanged(true)
                }

                override fun onLost(network: Network) {
                    graph.onNetworkChanged(false)
                }
            },
        )
    }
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
            offline = intent.getBooleanExtra(EXTRA_FAKE_OFFLINE, false),
        )
    }
}
