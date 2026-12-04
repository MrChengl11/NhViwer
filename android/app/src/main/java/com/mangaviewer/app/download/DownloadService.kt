package com.mangaviewer.app.download
import com.mangaviewer.app.i18n.AppLocale
import com.mangaviewer.app.i18n.activeTasks
import com.mangaviewer.app.i18n.notificationLine


import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.mangaviewer.app.MainActivity
import com.mangaviewer.app.MangaApp
import com.mangaviewer.app.R
import com.mangaviewer.app.data.db.DOWNLOAD_STATUS_QUEUED
import com.mangaviewer.app.data.db.DOWNLOAD_STATUS_RUNNING
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * 下载前台服务：让 app 切后台 / 锁屏时下载不被系统回收。
 *
 * 服务本身不下载，只把 [com.mangaviewer.app.data.repo.DownloadRepository] 的进度投影到一条
 * 常驻通知上；下载仍由仓库的协程池执行。没有任何排队/进行中任务时自动 stopSelf。
 *
 * 注意：启动顺序是 onStartCommand -> 复位残留任务 -> 开始下载 -> 再 startForeground，
 * 这样 onCreate 里不会因为"任务表还是空的"而立刻把自己停掉。
 */
class DownloadService : Service() {

    private val serviceJob = SupervisorJob()
    private val scope = CoroutineScope(Dispatchers.Main + serviceJob)
    private var watchJob: Job? = null
    /** 队列清空后的延迟复核协程；期间有新任务会被取消。 */
    private var idleStopJob: Job? = null
    private var started = false

    private val container by lazy { (application as MangaApp).container }

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            container.downloads.pauseAll()
            stopSelfSafe()
            return START_NOT_STICKY
        }
        Log.i(TAG, "onStartCommand")
        startWatch()
        if (intent?.action != ACTION_STOP) {
            scope.launch {
                // 冷启动 / 被动重启：把残留的 RUNNING、QUEUED 复位后再重新排队继续。
                container.downloads.resumeInterrupted()
                container.downloads.startAll()
            }
        }
        return START_STICKY
    }

    private fun startWatch() {
        if (watchJob != null) return
        startForegroundCompat(AppLocale.strings().service.preparing)
        watchJob = scope.launch {
            Log.i(TAG, "watch started")
            container.downloads.observeAll().collectLatest { list ->
                val active = list.filter {
                    it.status == DOWNLOAD_STATUS_RUNNING || it.status == DOWNLOAD_STATUS_QUEUED
                }
                Log.d(TAG, "tick size=" + list.size + " active=" + active.size)
                if (active.isEmpty()) {
                    // Room 的 Flow 只在数据变化时发射，不能靠"连续 N 次空列表"计时：
                    // 最后一次状态落库（DONE）之后不会再有新发射，服务会永远停不下来。
                    // 改为空队列时启动一次延迟复核，复核仍无活跃任务才收工。
                    scheduleIdleStop()
                    return@collectLatest
                }
                idleStopJob?.cancel()
                idleStopJob = null
                val done = active.sumOf { it.donePages }
                val total = active.sumOf { it.totalPages }
                val progress = if (total > 0) (done * 100 / total) else 0
                val title =
                    if (active.size == 1) active.first().title else AppLocale.strings().activeTasks(active.size)
                val text = AppLocale.strings().notificationLine(title, done, total)
                startForegroundCompat(text)
                updateNotification(text, progress)
            }
        }
    }

    /**
     * 队列清空后延迟一会儿再确认一次：enqueue -> runTask 置 RUNNING、服务启动时
     * resumeInterrupted -> startAll 都有几十毫秒的"看起来没任务"窗口。
     * 复核时若仍有活跃任务（例如暂停中的任务协程还没退出），继续等下一轮，
     * 因为 Room Flow 之后可能不再发射，不能只检查一次。
     */
    private fun scheduleIdleStop() {
        if (idleStopJob?.isActive == true) return
        idleStopJob = scope.launch {
            while (true) {
                delay(IDLE_GRACE_MS)
                val stillActive = container.downloads.hasActiveTasks()
                Log.i(TAG, "idle check stillActive=" + stillActive)
                if (!stillActive) {
                    stopSelfSafe()
                    return@launch
                }
            }
        }
    }

    override fun onDestroy() {
        watchJob?.cancel()
        idleStopJob?.cancel()
        serviceJob.cancel()
        // 被外部 stopService 销毁时也把通知收掉，避免留下一条无法划掉的常驻通知。
        if (started) {
            runCatching { stopForeground(Service.STOP_FOREGROUND_REMOVE) }
            started = false
        }
        runCatching { getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID) }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startForegroundCompat(text: String) {
        if (started) {
            updateNotification(text, -1)
            return
        }
        val notification = build(text, -1)
        Log.i(TAG, "startForeground type=dataSync")
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            started = true
        } catch (e: Exception) {
            Log.w(TAG, "startForeground failed", e)
            stopSelf()
        }
    }

    private fun updateNotification(text: String, progress: Int) {
        if (!started) return
        val manager = getSystemService(NotificationManager::class.java)
        runCatching { manager.notify(NOTIFICATION_ID, build(text, progress)) }
    }

    private fun build(text: String, progress: Int): android.app.Notification {
        val open = PendingIntent.getActivity(
            this,
            100,
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val pause = PendingIntent.getService(
            this,
            101,
            Intent(this, DownloadService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_download)
            .setContentTitle(AppLocale.strings().service.notificationTitle)
            .setContentText(text)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .addAction(0, AppLocale.strings().service.pauseAll, pause)
        if (progress >= 0) builder.setProgress(100, progress.coerceIn(0, 100), false)
        else builder.setProgress(0, 0, true)
        return builder.build()
    }

    private fun stopSelfSafe() {
        started = false
        watchJob?.cancel()
        watchJob = null
        idleStopJob?.cancel()
        idleStopJob = null
        // 显式移除前台通知再回收服务：只靠 stopSelf 在部分系统上通知会残留。
        runCatching { stopForeground(Service.STOP_FOREGROUND_REMOVE) }
        runCatching { getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID) }
        stopSelf()
    }

    private fun createChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        // 每次都重建一次：切换语言后通知渠道名也要跟着变，已存在的渠道允许被更新。
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                AppLocale.strings().service.channelName,
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = AppLocale.strings().service.channelDesc
                setShowBadge(false)
            },
        )
    }

    companion object {
        private const val TAG = "DownloadService"
        private const val CHANNEL_ID = "download_progress"
        private const val NOTIFICATION_ID = 0x4d41
        /** 队列清空后的复核等待时间：覆盖 enqueue -> RUNNING / resume -> startAll 的竞态窗口。 */
        private const val IDLE_GRACE_MS = 1_500L

        const val ACTION_START = "com.mangaviewer.app.download.START"
        const val ACTION_STOP = "com.mangaviewer.app.download.STOP"

        fun start(context: Context) {
            val intent = Intent(context, DownloadService::class.java).setAction(ACTION_START)
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }.onFailure { Log.w(TAG, "start failed", it) }
            Log.i(TAG, "requested start")
        }

        fun stop(context: Context) {
            runCatching { context.stopService(Intent(context, DownloadService::class.java)) }
        }
    }
}
