package com.healthdiary.app

import android.app.Application
import com.healthdiary.app.data.AppContainer
import kotlinx.coroutines.launch

class HealthDiaryApp : Application() {
    var packageTrusted: Boolean = false
        private set

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        com.healthdiary.app.util.AppCopy.initialize(this)
        packageTrusted = com.healthdiary.app.util.PackageTrust.verify(this)
        if (!packageTrusted) return
        com.healthdiary.app.util.AppFramePolicy.install(this)
        container = AppContainer(this)
        runCatching {
            androidx.camera.lifecycle.ProcessCameraProvider.getInstance(this)
            com.healthdiary.app.ui.components.CameraWarmup.prewarm(this)
        }
        container.startBackgroundNotifications()
        container.startXiaoyiCareSync()
        container.startEatingWindowSync()
        if (com.healthdiary.app.BuildConfig.LIFE_COMPANION_ENABLED) com.healthdiary.app.ui.life.LifeCompanion.refresh(this)
        // 逐条行程提醒：进程一起来就盯着，和有没有打开行程页无关
        container.startReminderSync()
        // 通知栏联动：行程被做完（不管是在 App 里勾的，还是通知上按的「完成」）
        // 要把对应的那条通知撤掉，并重算「今天还有 N 件事」那句
        container.startAgendaNotificationDismiss()
        // 学习提醒同理：进程一起来就把库里启用的那几条重新排进 AlarmManager。
        // 不重排的话，手机一重启，用户昨天设好的提醒就永远不响了
        container.syncStudyRemindersOnce()
    }
}
