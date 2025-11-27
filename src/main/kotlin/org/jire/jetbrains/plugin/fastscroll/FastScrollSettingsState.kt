package org.jire.jetbrains.plugin.fastscroll

import java.awt.event.MouseWheelEvent

/**
 * 缓动曲线枚举 / Easing curve enumeration
 */
enum class EasingCurve(val displayName: String, val displayNameZh: String) {
    LINEAR("Linear", "线性"),
    EASE_OUT("Ease Out", "缓出"), 
    EASE_IN_OUT("Ease In Out", "缓入缓出");
    
    override fun toString(): String {
        return "$displayName / $displayNameZh"
    }
}

data class FastScrollSettingsState(
    @Volatile var useBlockIncrement: Boolean = true,

    @Volatile var blockIncrementMultiplier: Double = 1.0,
    @Volatile var unitIncrementMultiplier: Double = 20.0,

    @Volatile var requireCtrl: Boolean = true,
    @Volatile var requireAlt: Boolean = false,
    @Volatile var requireShift: Boolean = false,
    
    @Volatile var enableSmoothScroll: Boolean = true,
    @Volatile var smoothScrollDuration: Double = 0.2, // 平滑滚动动画时间（秒），范围0-1
    @Volatile var smoothScrollDistanceMultiplier: Double = 1.0,
    
    // VS Code 风格的智能动画策略 / VS Code style smart animation strategy
    @Volatile var enableSmartAnimation: Boolean = true,
    @Volatile var longScrollThreshold: Double = 500.0, // 长距离滚动阈值（像素）
    @Volatile var enableSegmentedAnimation: Boolean = true,
    
    // 缓动曲线设置 / Easing curve settings
    @Volatile var easingCurve: EasingCurve? = EasingCurve.EASE_OUT,
) {

    fun modifiersMatch(e: MouseWheelEvent): Boolean {
        // All selected modifiers must be held; unselected modifiers are ignored.
        if (requireCtrl && !e.isControlDown) return false
        if (requireAlt && !e.isAltDown) return false
        if (requireShift && !e.isShiftDown) return false

        // If user unchecked all boxes, treat as "no modifier required".
        return true
    }

}
