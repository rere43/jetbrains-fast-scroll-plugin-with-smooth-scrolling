package org.jire.jetbrains.plugin.fastscroll

import com.intellij.ide.IdeEventQueue
import com.intellij.util.ui.UIUtil
import java.awt.AWTEvent
import java.awt.Component
import java.awt.event.MouseWheelEvent
import javax.swing.JScrollBar
import javax.swing.JScrollPane
import javax.swing.JViewport
import javax.swing.SwingUtilities
import javax.swing.Timer
import java.awt.event.ActionEvent
import java.awt.event.ActionListener
import kotlin.math.pow

object FastScrollEventDispatcher : IdeEventQueue.EventDispatcher {

    private val smoothScrollAnimator = SmoothScrollAnimator()

    override fun dispatch(e: AWTEvent): Boolean {
        if (e !is MouseWheelEvent) return false
        if (e.isConsumed) return false

        val state = FastScrollSettings.state
        if (!state.modifiersMatch(e)) return false

        val preciseWheelRotation = e.preciseWheelRotation
        val rotation =
            if (preciseWheelRotation == 0.0)
                e.wheelRotation.toDouble()
            else
                preciseWheelRotation
        if (rotation == 0.0) return false // no scroll

        val component = e.component ?: return false

        val target = UIUtil.getDeepestComponentAt(component, e.x, e.y) ?: return false

        val scrollBar = target.findScrollBar(e.isShiftDown) ?: return false

        e.consume()

        val useBlockIncrement = state.useBlockIncrement
        val direction = if (rotation < 0) -1 else 1
        val increment =
            if (useBlockIncrement) scrollBar.getBlockIncrement(direction)
            else scrollBar.getUnitIncrement(direction)
        val multiplier =
            if (useBlockIncrement) state.blockIncrementMultiplier
            else state.unitIncrementMultiplier

        // 基础滚动距离（受 block/unit multiplier 影响）
        val baseIncrement = increment * rotation * multiplier

        // 平滑滚动时再乘以距离倍率，方便整体加速/减速
        val valueIncrement =
            if (state.enableSmoothScroll)
                baseIncrement * state.smoothScrollDistanceMultiplier
            else
                baseIncrement
        
        // 根据设置选择滚动方式
        if (state.enableSmoothScroll) {
            smoothScrollAnimator.scrollTo(scrollBar, scrollBar.value + valueIncrement.toInt())
        } else {
            // 直接设置值（原有方式）
            scrollBar.value += valueIncrement.toInt()
        }
        return true
    }

    private inline fun <reified T : Component> Component.ancestor(): T? =
        SwingUtilities.getAncestorOfClass(T::class.java, this) as? T

    private fun Component.nearestScrollPane(): JScrollPane? =
        when (this) {
            is JScrollPane -> this
            is JViewport -> ancestor<JScrollPane>()
            else -> ancestor<JScrollPane>()
        }

    private fun Component.findScrollBar(preferHorizontal: Boolean = false): JScrollBar? {
        val sp = nearestScrollPane() ?: return null
        val v = sp.verticalScrollBar
        val h = sp.horizontalScrollBar
        return if (preferHorizontal)
            (h?.takeIf { it.isVisible } ?: v)
        else
            (v?.takeIf { it.isVisible } ?: h)
    }

}

/**
 * VS Code 风格的平滑滚动动画器
 * 支持智能动画策略、分段动画和性能优化
 */
class SmoothScrollAnimator : ActionListener {
    private var timer: Timer? = null
    private var scrollBar: JScrollBar? = null
    private var targetValue: Int = 0
    private var startValue: Int = 0
    private var startTime: Long = 0
    private var duration: Long = 200 // 动画持续时间（毫秒）
    private var isAnimating = false // 动画状态标志
    
    fun scrollTo(scrollBar: JScrollBar, targetValue: Int) {
        val currentValue = scrollBar.value
        val isSameScrollBar = this.scrollBar === scrollBar
        val isRunning = isAnimating

        // 计算滚动距离
        val scrollDistance = kotlin.math.abs(targetValue - currentValue)
        
        // 获取设置
        val state = FastScrollSettings.state
        
        // 智能动画策略：根据滚动距离选择动画方式
        val newTarget = if (isRunning && isSameScrollBar) {
            // 上一次动画还没走完：保留剩余滚动量，再叠加本次滚动的增量
            val remaining = this.targetValue - currentValue
            val delta = targetValue - currentValue
            currentValue + remaining + delta
        } else {
            // 没有正在运行的动画，或切换了滚动条：只使用本次滚动量
            targetValue
        }

        // 停止当前动画
        stopAnimation()

        this.scrollBar = scrollBar
        this.startValue = currentValue
        this.targetValue = newTarget.coerceIn(0, scrollBar.maximum - scrollBar.visibleAmount)
        this.startTime = System.currentTimeMillis()

        // 计算动画时长
        val settingsDuration = state.smoothScrollDuration
        this.duration = if (state.enableSmartAnimation) {
            calculateSmartDuration(scrollDistance, settingsDuration)
        } else {
            (settingsDuration * 1000).toLong()
        }

        // 短距离直接跳转
        if (this.duration <= 0 || kotlin.math.abs(this.targetValue - startValue) < 5) {
            scrollBar.value = this.targetValue
            return
        }

        // 启动动画
        startAnimation()
    }
    
    /**
     * VS Code 风格的智能时长计算
     */
    private fun calculateSmartDuration(scrollDistance: Int, baseDuration: Double): Long {
        val state = FastScrollSettings.state
        
        if (!state.enableSegmentedAnimation || scrollDistance < state.longScrollThreshold.toInt()) {
            // 短距离：使用基础时长
            return (baseDuration * 1000).toLong()
        }
        
        // 长距离：使用分段动画策略，稍微缩短单段时长
        val segmentCount = (scrollDistance.toDouble() / state.longScrollThreshold).coerceAtMost(3.0).toInt()
        val segmentDuration = baseDuration / segmentCount.coerceAtLeast(1)
        
        return (segmentDuration * 1000).toLong()
    }
    
    /**
     * 启动动画，避免重复调度
     */
    private fun startAnimation() {
        if (isAnimating) return
        
        isAnimating = true
        timer = Timer(16, this) // 约60fps，与 VS Code 一致
        timer?.start()
    }
    
    /**
     * 停止动画并清理资源
     */
    private fun stopAnimation() {
        timer?.stop()
        timer = null
        isAnimating = false
    }
    
    override fun actionPerformed(e: ActionEvent) {
        if (!isAnimating || scrollBar == null) {
            stopAnimation()
            return
        }
        
        val currentTime = System.currentTimeMillis()
        val elapsed = currentTime - startTime
        val progress = (elapsed.toDouble() / duration).coerceIn(0.0, 1.0)
        
        // 使用缓动函数使动画更自然
        val easedProgress = when (FastScrollSettings.state.easingCurve) {
            EasingCurve.LINEAR -> progress
            EasingCurve.EASE_OUT -> easeOutCubic(progress)
            EasingCurve.EASE_IN_OUT -> easeInOutCubic(progress)
            null -> easeOutCubic(progress) // 默认使用 easeOutCubic
        }
        
        val currentValue = (startValue + (targetValue - startValue) * easedProgress).toInt()
        
        scrollBar?.value = currentValue
        
        if (progress >= 1.0) {
            stopAnimation()
        }
    }
    
    /**
     * VS Code 风格的 easeOutCubic 缓动函数
     * 提供自然的减速效果，适合滚动场景
     */
    private fun easeOutCubic(t: Double): Double {
        val p = t - 1.0
        return p * p * p + 1.0
    }
    
    /**
     * 原有的 easeInOutCubic 缓动函数
     * 保留作为备选方案
     */
    private fun easeInOutCubic(t: Double): Double {
        return if (t < 0.5) {
            4 * t * t * t
        } else {
            val p = 2 * t - 2
            1 + p * p * p / 2
        }
    }
}
