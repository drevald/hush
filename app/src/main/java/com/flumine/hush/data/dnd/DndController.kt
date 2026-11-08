package com.flumine.hush.data.dnd

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import com.flumine.hush.domain.model.UserSettings

/**
 * Снимок системного состояния звука до включения «Hushа».
 */
data class DndState(
    val ringerMode: Int,
    val interruptionFilter: Int
)

/**
 * Инкапсулирует работу с системными API: DND и режим звонка.
 *
 * Стратегия:
 *  - если выдан доступ к политике уведомлений — используем полноценный DND;
 *  - иначе — деградируем до беззвучного режима звонка.
 */
class DndController(private val context: Context) {

    private val notificationManager: NotificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private val audioManager: AudioManager =
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    /** Выдан ли пользователем доступ к режиму «Не беспокоить». */
    fun hasPolicyAccess(): Boolean = notificationManager.isNotificationPolicyAccessGranted

    /** Интент на экран выдачи доступа к DND. */
    fun policyAccessIntent(): Intent =
        Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** Снять текущее состояние звука, чтобы потом вернуть его как было. */
    fun captureState(): DndState = DndState(
        ringerMode = audioManager.ringerMode,
        interruptionFilter = notificationManager.currentInterruptionFilter
    )

    /**
     * Включить тихий режим.
     *
     * @return true, если сработал полноценный DND; false — если использован fallback.
     */
    fun enableDnd(settings: UserSettings): Boolean {
        if (hasPolicyAccess()) {
            val filter = resolveFilter(settings)
            return runCatching {
                notificationManager.setInterruptionFilter(filter)
                true
            }.getOrDefault(false)
        }
        return enableSilentFallback()
    }

    /**
     * Восстановить ранее сохранённое состояние.
     */
    fun restoreState(state: DndState) {
        if (hasPolicyAccess() && state.interruptionFilter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN) {
            runCatching {
                notificationManager.setInterruptionFilter(state.interruptionFilter)
            }
        }
        if (state.ringerMode in AudioManager.RINGER_MODE_SILENT..AudioManager.RINGER_MODE_NORMAL) {
            runCatching {
                audioManager.ringerMode = state.ringerMode
            }
        }
    }

    /**
     * Принудительно вернуть звук, если сохранённое состояние недоступно.
     */
    fun restoreToNormal() {
        if (hasPolicyAccess()) {
            runCatching {
                notificationManager.setInterruptionFilter(
                    NotificationManager.INTERRUPTION_FILTER_ALL
                )
            }
        }
        runCatching {
            audioManager.ringerMode = AudioManager.RINGER_MODE_NORMAL
        }
    }

    private fun enableSilentFallback(): Boolean {
        return runCatching {
            audioManager.ringerMode = AudioManager.RINGER_MODE_SILENT
            false
        }.getOrDefault(false)
    }

    /**
     * Выбор фильтра прерываний по настройкам пользователя.
     * PRIORITY пропускает будильники; если будильники тоже глушим — берём NONE.
     */
    private fun resolveFilter(settings: UserSettings): Int {
        val muteAlarms = settings.muteAlarms
        return if (muteAlarms) {
            NotificationManager.INTERRUPTION_FILTER_NONE
        } else {
            NotificationManager.INTERRUPTION_FILTER_PRIORITY
        }
    }

    /** Проверка, что системный API доступен на этой версии Android. */
    fun isSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
}
