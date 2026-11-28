package com.example.core.system

import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import android.hardware.display.DisplayManager
import android.hardware.input.InputManager
import android.os.Build
import android.provider.Settings
import android.view.Display
import android.view.InputDevice
import androidx.compose.runtime.Immutable

@Immutable
data class DeXShortcut(
    val keys: String,
    val description: String
)

object DeXModeDetector {

    val shortcuts: List<DeXShortcut> = listOf(
        DeXShortcut("Ctrl + 1", "Главная (Дом)"),
        DeXShortcut("Ctrl + 2", "Запустить Focus"),
        DeXShortcut("Ctrl + 3", "Проекты"),
        DeXShortcut("Ctrl + 4", "Вызовы"),
        DeXShortcut("Ctrl + 5 / Ctrl + M", "Музыка (открыть / свернуть)"),
        DeXShortcut("Ctrl + 6", "My Timeline (Хронология жизни)"),
        DeXShortcut("Ctrl + 7 / Ctrl + K", "База знаний"),
        DeXShortcut("Ctrl + 8", "Профиль и Настройки"),
        DeXShortcut("Ctrl + 9", "What If"),
        DeXShortcut("Ctrl + 0", "ИИ-помощник"),
        DeXShortcut("Ctrl + Enter", "Старт / Стоп режима Focus"),
        DeXShortcut("Пробел / Ctrl + Пробел", "Пауза / Старт музыки"),
        DeXShortcut("Ctrl + ← / Ctrl + →", "Предыдущий / следующий трек"),
        DeXShortcut("Ctrl + ↑ / Ctrl + ↓", "Громкость музыки ±10%"),
        DeXShortcut("F1 / Ctrl + /", "Справка по горячим клавишам DeX"),
        DeXShortcut("Esc", "Закрыть плеер, диалог или выйти из Focus")
    )

    fun isSamsungDeXActive(context: Context): Boolean {
        return isDeXConfiguration(context.resources.configuration, context)
    }

    fun isDeXConfiguration(config: Configuration, context: Context? = null): Boolean {
        // 1. Official Samsung One UI DeX reflection check: semDesktopModeEnabled == SEM_DESKTOP_MODE_ENABLED (1)
        val semDesktop = runCatching {
            val enabledConst = runCatching {
                Configuration::class.java.getField("SEM_DESKTOP_MODE_ENABLED").getInt(null)
            }.getOrDefault(1)
            val currentField = runCatching {
                Configuration::class.java.getField("semDesktopModeEnabled")
            }.getOrElse {
                Configuration::class.java.getDeclaredField("semDesktopModeEnabled").apply { isAccessible = true }
            }
            currentField.getInt(config) == enabledConst
        }.getOrDefault(false)
        if (semDesktop) return true

        // 2. Configuration string markers (One UI Classic DeX & New DeX freeform windowing)
        val configDump = runCatching { config.toString().lowercase() }.getOrDefault("")
        if (configDump.contains("semdesktopmodeenabled=1") ||
            configDump.contains("dex/1") ||
            configDump.contains("dexmode=1") ||
            configDump.contains("new_dex=1")
        ) {
            return true
        }
        val isFreeformWindow = configDump.contains("windowingmode=freeform")
        val isSamsungDevice = Build.MANUFACTURER.equals("samsung", ignoreCase = true) ||
            Build.BRAND.equals("samsung", ignoreCase = true)
        if (isFreeformWindow && (isSamsungDevice || config.screenWidthDp >= 500)) {
            return true
        }

        // 3. Android standard Desk UI Mode
        val uiDesktop = (config.uiMode and Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_DESK
        if (uiDesktop) return true

        if (context != null) {
            // 4. UiModeManager check
            val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
            if (uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_DESK) {
                return true
            }

            // 5. Samsung SemDesktopModeManager system service ("desktopmode")
            val semManagerActive = runCatching {
                val desktopMgr = context.getSystemService("desktopmode") ?: return@runCatching false
                val state = desktopMgr.javaClass.getMethod("getDesktopModeState").invoke(desktopMgr)
                    ?: return@runCatching false
                val enabledVal = runCatching {
                    state.javaClass.getMethod("getEnabled").invoke(state) as? Int
                }.getOrNull() ?: runCatching {
                    state.javaClass.getField("enabled").getInt(state)
                }.getOrNull()
                // SemDesktopModeState: ENABLING = 3, ENABLED = 4
                if (enabledVal == 3 || enabledVal == 4) {
                    true
                } else {
                    val str = state.toString().uppercase()
                    str.contains("ENABLED") && !str.contains("DISABLED")
                }
            }.getOrDefault(false)
            if (semManagerActive) return true

            // 6. Samsung Settings.Global / Settings.System DeX flags (New DeX, DeX on PC, Classic DeX)
            val settingsActive = runCatching {
                val cr = context.contentResolver
                Settings.Global.getInt(cr, "dexonpc_connection_state", 0) == 1 ||
                    Settings.Global.getInt(cr, "desktop_mode", 0) == 1 ||
                    Settings.Global.getInt(cr, "new_dex", 0) == 1 ||
                    Settings.Global.getInt(cr, "sem_desktop_mode", 0) == 1 ||
                    Settings.System.getInt(cr, "new_dex", 0) == 1 ||
                    Settings.System.getInt(cr, "dexonpc_connection_state", 0) == 1 ||
                    Settings.System.getInt(cr, "desktop_mode", 0) == 1
            }.getOrDefault(false)
            if (settingsActive) return true

            // 7. Current Activity rendered on a secondary / external monitor display (API 30+)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val currentDisplayId = runCatching { context.display?.displayId }.getOrNull()
                if (currentDisplayId != null && currentDisplayId != Display.DEFAULT_DISPLAY) {
                    return true
                }
            }

            // 8. DisplayManager secondary monitor / DeX display check
            val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
            val displays = dm?.displays.orEmpty()
            val hasDeXNamedDisplay = displays.any { display ->
                val name = display.name?.lowercase().orEmpty()
                name.contains("dex") || name.contains("desktop")
            }
            if (hasDeXNamedDisplay) return true

            val hasActiveExternalDisplay = config.screenWidthDp >= 600 && displays.any { display ->
                display.displayId != Display.DEFAULT_DISPLAY && display.state != Display.STATE_OFF
            }
            if (hasActiveExternalDisplay) return true

            // 9. Samsung wide screen (>= 600dp) with attached desktop peripherals (mouse / touchpad / keyboard)
            if (isSamsungDevice && config.screenWidthDp >= 600) {
                val hasExternalInput = hasDesktopInputPeripherals(context, config)
                if (hasExternalInput) return true
            }
        }

        return false
    }

    private fun hasDesktopInputPeripherals(context: Context, config: Configuration): Boolean {
        if (config.keyboard != Configuration.KEYBOARD_NOKEYS &&
            config.hardKeyboardHidden != Configuration.HARDKEYBOARDHIDDEN_YES
        ) {
            return true
        }
        val im = context.getSystemService(Context.INPUT_SERVICE) as? InputManager ?: return false
        return runCatching {
            im.inputDeviceIds.any { id ->
                val dev = im.getInputDevice(id) ?: return@any false
                if (dev.isVirtual) return@any false
                val hasPointer = (dev.sources and InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE ||
                    (dev.sources and InputDevice.SOURCE_TOUCHPAD) == InputDevice.SOURCE_TOUCHPAD
                val hasAlphaKeyboard = dev.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC
                hasPointer || hasAlphaKeyboard
            }
        }.getOrDefault(false)
    }
}
