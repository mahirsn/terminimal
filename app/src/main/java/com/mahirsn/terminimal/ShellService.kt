package com.mahirsn.terminimal

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.FileObserver
import java.io.File
import android.os.Binder
import android.os.PowerManager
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
        internal var appearance by mutableStateOf<Appearance?>(null)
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
        val notify = defaults.notify != next.notify
        defaults = next
        next.store(prefs)
        if (notify && openTabs.isNotEmpty()) showNotification()
    }

    internal var snippets by mutableStateOf<List<Snippet>>(emptyList())
        private set

    internal fun saveSnippet(old: Snippet?, next: Snippet) {
        val index = snippets.indexOf(old)
        storeSnippets(if (index < 0) snippets + next else snippets.toMutableList().also { it[index] = next })
    }

    internal fun removeSnippet(snippet: Snippet) = storeSnippets(snippets - snippet)

    private fun storeSnippets(next: List<Snippet>) {
        snippets = next
        prefs.edit().putString("snippets", Snippet.encode(next)).apply()
    }

    internal fun history(tab: Tab): List<String> = tab.distro?.let {
        val rootfs = store.rootfs(it)
        History.read(rootfs, File(rootfs, "root"))
    } ?: History.read(packages.home, packages.home)

    internal var side by mutableStateOf<Boolean?>(null)
        private set

    internal fun showSide(show: Boolean) {
        side = show
        prefs.edit().putBoolean("side", show).apply()
    }

    private var wake: PowerManager.WakeLock? = null
    val awake get() = wake?.isHeld == true

    private fun toggleWake() {
        val held = wake
        if (held?.isHeld == true) {
            held.release()
            wake = null
        } else {
            wake = getSystemService(PowerManager::class.java)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "terminimal:sessions").apply { acquire() }
        }
        showNotification()
    }

    fun closeAll() {
        openTabs.toList().forEach(::close)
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

    var storageGranted by mutableStateOf(false)
        private set
    var storageLinked by mutableStateOf(false)
        private set
    var storageAsked by mutableStateOf(false)
    var storageNote by mutableStateOf<String?>(null)
        private set
    private var linkWhenGranted = false

    private var storageWatch: FileObserver? = null

    private fun watchStorageRequests() {
        val dir = packages.requests.apply { mkdirs() }
        storageWatch = object : FileObserver(dir, CLOSE_WRITE or CREATE or MOVED_TO) {
            override fun onEvent(event: Int, path: String?) {
                if (path != Packages.STORAGE_REQUEST) return
                File(dir, path).delete()
                main.post { onStorageRequest() }
            }
        }.also { it.startWatching() }
        File(dir, Packages.STORAGE_REQUEST).takeIf { it.exists() }?.let { it.delete(); onStorageRequest() }
    }

    private fun onStorageRequest() {
        linkWhenGranted = true
        if (Storage.granted(this)) refreshStorage()
        else {
            storageAsked = true
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        }
    }

    fun requestStorageLinks() {
        linkWhenGranted = true
        refreshStorage()
    }

    fun refreshStorage() {
        storageGranted = Storage.granted(this)
        val targets = runCatching { Storage.targets(this) }.getOrDefault(emptyList())
        if (storageGranted && linkWhenGranted) {
            linkWhenGranted = false
            storageNote = try {
                val kept = Storage.link(packages.home, targets)
                if (kept.isEmpty()) null else "Kept existing files in ~/storage: ${kept.joinToString()}"
            } catch (e: Exception) {
                "Could not create ~/storage: ${e.message}"
            }
        }
        if (!storageGranted) storageNote = null
        storageLinked = Storage.linked(packages.home, targets)
    }

    override fun onCreate() {
        super.onCreate()
        defaults = Defaults.read(prefs)
        snippets = Snippet.decode(prefs.getString("snippets", null))
        side = if (prefs.contains("side")) prefs.getBoolean("side", true) else null
        worker.execute { store.list().let { main.post { distros = it } } }
        runCatching { watchStorageRequests() }
        refreshStorage()
        packagesReady = packages.installed
        if (packagesReady) runCatching { packages.repair() }
        if (!packagesReady) setUpPackages()
        val notifications = getSystemService(NotificationManager::class.java)
        notifications.createNotificationChannel(
            NotificationChannel(CHANNEL, "Terminal sessions", NotificationManager.IMPORTANCE_LOW)
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            EXIT -> closeAll()
            WAKE -> toggleWake()
        }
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
        tab.appearance = source?.appearance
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
            wake?.takeIf { it.isHeld }?.release()
            wake = null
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
        if (!defaults.notify) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            return
        }
        fun action(name: String, title: String) = Notification.Action.Builder(
            null, title,
            PendingIntent.getService(this, name.hashCode(), Intent(this, ShellService::class.java).setAction(name), PendingIntent.FLAG_IMMUTABLE)
        ).build()
        val count = openTabs.size
        val notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.prompt)
            .setContentTitle("Terminimal")
            .setContentText((if (count == 1) "1 session" else "$count sessions") + if (awake) " · wake lock held" else "")
            .setContentIntent(pending)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .addAction(action(EXIT, "Exit"))
            .addAction(action(WAKE, if (awake) "Release wake lock" else "Acquire wake lock"))
            .build()
        startForeground(1, notification)
    }

    override fun onDestroy() {
        storageWatch?.stopWatching()
        cancelInstall.set(true)
        worker.shutdownNow()
        setupWorker.shutdownNow()
        openTabs.forEach { it.session.close() }
        openTabs.clear()
        super.onDestroy()
    }

    private companion object {
        const val CHANNEL = "sessions"
        const val EXIT = "tm.mahirsn.EXIT"
        const val WAKE = "tm.mahirsn.WAKE"
    }
}
