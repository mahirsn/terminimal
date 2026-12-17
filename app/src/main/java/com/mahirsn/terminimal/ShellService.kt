package com.mahirsn.terminimal

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Binder
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import android.os.Handler
import android.os.Looper
import com.mahirsn.terminimal.linux.Distro
import com.mahirsn.terminimal.linux.DistroStore
import com.mahirsn.terminimal.linux.ImageRef
import com.mahirsn.terminimal.packages.Packages
import com.mahirsn.terminimal.terminal.Launch
import com.mahirsn.terminimal.terminal.ShellSession
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class ShellService : Service() {
    inner class LocalBinder : Binder() {
        val service get() = this@ShellService
    }

    class Tab(val id: Int, label: String, val session: ShellSession, val distro: Distro?) {
        var label by mutableStateOf(label)
            internal set
        internal var keys by mutableStateOf<ShortcutProfile?>(null)
        var failed by mutableStateOf(false)
            internal set
    }

    private val openTabs = mutableStateListOf<Tab>()
    val tabs: List<Tab> get() = openTabs
    var active by mutableStateOf<Tab?>(null)
        private set
    private val prefs by lazy { getSharedPreferences("terminal", MODE_PRIVATE) }
    internal var defaults by mutableStateOf(Defaults())
        private set

    internal fun save(next: Defaults) {
        defaults = next
        next.store(prefs)
    }

    data class Install(
        val name: String, val stage: String, val done: Long = 0, val total: Long = 0,
        val error: String? = null, val finished: Distro? = null
    )

    internal val store by lazy { DistroStore(this) }
    var distros by mutableStateOf<List<Distro>>(emptyList())
        private set
    var install by mutableStateOf<Install?>(null)
        private set
    private var nextId = 1
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private var cancelInstall = AtomicBoolean(false)

    data class Setup(val stage: String, val fraction: Float = 0f, val error: String? = null)

    internal val packages by lazy { Packages(this) }
    var setup by mutableStateOf<Setup?>(null)
        private set
    var packagesReady by mutableStateOf(false)
        private set
    var waiting by mutableStateOf(false)
        private set
    private val setupWorker = Executors.newSingleThreadExecutor()

    override fun onCreate() {
        super.onCreate()
        defaults = Defaults.read(prefs)
        worker.execute { store.list().let { main.post { distros = it } } }
        packagesReady = packages.installed
        if (!packagesReady) setUpPackages()
        val notifications = getSystemService(NotificationManager::class.java)
        notifications.createNotificationChannel(
            NotificationChannel(CHANNEL, "Terminal sessions", NotificationManager.IMPORTANCE_LOW)
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (openTabs.isNotEmpty()) showNotification()
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent) = LocalBinder()

    fun open() {
        when {
            packagesReady -> create(packages.launch(), "Shell", null, null)
            packages.supported -> {
                setUpPackages()
                waiting = true
            }
            else -> openSystemShell()
        }
    }

    fun openSystemShell() {
        waiting = false
        create(Launch.android(this), "Shell", null, null)
    }

    fun stopWaiting() {
        waiting = false
    }

    fun setUpPackages() {
        if (!packages.supported || packagesReady || setup?.error == null && setup != null) return
        setup = Setup("Starting")
        setupWorker.execute {
            var last = 0L
            val result = runCatching {
                packages.install({ stage, fraction ->
                    val now = System.nanoTime()
                    if (now - last > 100_000_000) {
                        last = now
                        main.post { setup = Setup(stage, fraction) }
                    }
                }, { false })
            }
            main.post {
                packagesReady = packages.installed
                setup = result.exceptionOrNull()?.let { Setup("Setup failed", error = it.message ?: it.javaClass.simpleName) }
                if (waiting && packagesReady) {
                    waiting = false
                    create(packages.launch(), "Shell", null, null)
                }
            }
        }
    }

    fun open(distro: Distro) {
        try {
            create(store.launch(distro), distro.name, distro, null)
        } catch (error: Exception) {
            install = Install(distro.name, "Unable to start", error = error.message ?: error.toString())
        }
    }

    fun duplicate(source: Tab) {
        if (source in openTabs) create(source.session.launch, source.distro?.name ?: "Shell", source.distro, source)
    }

    private fun create(launch: Launch, base: String, distro: Distro?, source: Tab?) {
        var n = 1
        val label = { if (distro != null && n == 1) base else "$base $n" }
        while (openTabs.any { it.label == label() }) n++
        val tab = Tab(nextId++, label(), ShellSession(launch, ::exited), distro)
        tab.keys = source?.keys
        openTabs.add(tab)
        active = tab
        startService(Intent(this, ShellService::class.java))
        showNotification()
    }

    fun install(name: String, ref: ImageRef) {
        if (install?.let { it.error == null && it.finished == null } == true) return
        val cancel = AtomicBoolean(false).also { cancelInstall = it }
        val id = store.newId(name)
        install = Install(name, "Starting")
        worker.execute {
            var last = 0L
            val result = runCatching {
                store.install(id, name, ref, { stage, done, total ->
                    val now = System.nanoTime()
                    if (now - last > 100_000_000 || done == total) {
                        last = now
                        main.post { if (!cancel.get()) install = Install(name, stage, done, total) }
                    }
                }, cancel::get)
            }
            val distros = store.list()
            main.post {
                this.distros = distros
                install = when {
                    cancel.get() -> null
                    result.isSuccess -> Install(name, "Installed", finished = result.getOrThrow())
                    else -> Install(name, "Install failed", error = result.exceptionOrNull()?.let {
                        it.message ?: it.javaClass.simpleName
                    })
                }
            }
        }
    }

    fun cancelInstall() {
        cancelInstall.set(true)
        install = null
    }

    fun dismissInstall() {
        if (install?.let { it.error != null || it.finished != null } == true) install = null
    }

    fun remove(distro: Distro) {
        openTabs.filter { it.distro?.id == distro.id }.forEach(::close)
        worker.execute {
            store.remove(distro)
            val distros = store.list()
            main.post { this.distros = distros }
        }
    }

    fun move(tab: Tab, by: Int) {
        val index = openTabs.indexOf(tab)
        if (index >= 0 && index + by in openTabs.indices) {
            openTabs.add(index + by, openTabs.removeAt(index))
        }
    }

    fun select(tab: Tab) {
        if (tab in openTabs) active = tab
    }

    fun close(tab: Tab) {
        if (openTabs.remove(tab)) {
            tab.session.close()
            updateActive(tab)
        }
    }

    private fun exited(session: ShellSession) {
        val tab = openTabs.firstOrNull { it.session === session } ?: return
        if (session.exitStatus != 0) {
            tab.failed = true
            return
        }
        openTabs.remove(tab)
        updateActive(tab)
    }

    private fun updateActive(removed: Tab) {
        if (active === removed) active = openTabs.lastOrNull()
        if (openTabs.isEmpty()) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        } else {
            showNotification()
        }
    }

    private fun showNotification() {
        val launch = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(this, 0, launch, PendingIntent.FLAG_IMMUTABLE)
        val count = openTabs.size
        val notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.prompt)
            .setContentTitle("Terminimal")
            .setContentText(if (count == 1) "1 active session" else "$count active sessions")
            .setContentIntent(pending)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
        startForeground(1, notification)
    }

    override fun onDestroy() {
        cancelInstall.set(true)
        worker.shutdownNow()
        setupWorker.shutdownNow()
        openTabs.forEach { it.session.close() }
        openTabs.clear()
        super.onDestroy()
    }

    private companion object {
        const val CHANNEL = "sessions"
    }
}
