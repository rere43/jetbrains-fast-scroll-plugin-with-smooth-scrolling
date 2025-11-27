package org.jire.jetbrains.plugin.fastscroll

import com.intellij.openapi.options.BoundConfigurable
import com.intellij.openapi.ui.DialogPanel
import com.intellij.ui.components.JBCheckBox
import com.intellij.ui.dsl.builder.BottomGap
import com.intellij.ui.dsl.builder.Cell
import com.intellij.ui.dsl.builder.bindItem
import com.intellij.ui.dsl.builder.bindSelected
import com.intellij.ui.dsl.builder.bindValue
import com.intellij.ui.dsl.builder.panel
import com.intellij.ui.dsl.builder.selected
import com.intellij.ui.layout.not
import org.jire.jetbrains.plugin.fastscroll.FastScrollSettings.Companion.state

class FastScrollConfigurable : BoundConfigurable("Fast-Scroll / 快速滚动") {

    override fun createPanel(): DialogPanel = panel {
        panel {
            group("Increment / 增量设置", false) {
                lateinit var useBlockIncrement: Cell<JBCheckBox>
                row {
                    useBlockIncrement = checkBox("Use block increment / 使用块增量")
                        .applyToComponent {
                            toolTipText = "Enable to match Eclipse / 启用以匹配 Eclipse 行为。"
                        }
                        .bindSelected(state::useBlockIncrement)
                    rowComment("Scrolls by the block increment instead of the unit increment / 使用块增量而非单位增量滚动。")
                    bottomGap(BottomGap.SMALL)
                }

                row {
                    spinner(1.0..20.0, 0.1)
                        .applyToComponent {
                            toolTipText = "Set to 1 to match Eclipse / 设置为 1 以匹配 Eclipse。"
                        }
                        .bindValue(state::blockIncrementMultiplier)
                    comment("The block increment multiplier / 块增量倍率。")
                }.visibleIf(useBlockIncrement.selected)
                row {
                    spinner(1.0..100.0, 1.0)
                        .bindValue(state::unitIncrementMultiplier)
                    comment("The unit increment multiplier / 单位增量倍率。")
                }.visibleIf(useBlockIncrement.selected.not())
            }

            group("Scroll Behavior / 滚动行为", false) {
                lateinit var enableSmoothScroll: Cell<JBCheckBox>
                row {
                    enableSmoothScroll = checkBox("Enable smooth scrolling / 启用平滑滚动")
                        .applyToComponent {
                            toolTipText = "Enable smooth animated scrolling instead of instant jumps / 启用平滑动画滚动而非瞬时跳跃。"
                        }
                        .bindSelected(state::enableSmoothScroll)
                    rowComment("Scroll smoothly with animation when enabled / 启用时使用动画平滑滚动。")
                }
                row {
                    spinner(0.0..1.0, 0.05)
                        .applyToComponent {
                            toolTipText = "Animation duration in seconds (0-1 second) / 动画时长（秒，0-1 秒）。"
                        }
                        .bindValue(state::smoothScrollDuration)
                    comment("Smooth scroll animation duration / 平滑滚动动画时长。")
                }.visibleIf(enableSmoothScroll.selected)
                row {
                    spinner(0.1..10.0, 0.1)
                        .bindValue(state::smoothScrollDistanceMultiplier)
                    comment("Smooth scroll distance multiplier / 平滑滚动距离倍率。")
                }.visibleIf(enableSmoothScroll.selected)
                
                // 缓动曲线选择 / Easing curve selection
                row {
                    comboBox(EasingCurve.values().toList())
                        .applyToComponent {
                            toolTipText = "Choose easing curve for animation / 选择动画的缓动曲线。"
                        }
                        .bindItem(state::easingCurve)
                    comment("Easing curve for smooth animation / 平滑动画的缓动曲线。")
                }.visibleIf(enableSmoothScroll.selected)
                
                // VS Code 风格的智能动画策略 / VS Code style smart animation strategy
                lateinit var enableSmartAnimation: Cell<JBCheckBox>
                row {
                    enableSmartAnimation = checkBox("Enable smart animation / 启用智能动画")
                        .applyToComponent {
                            toolTipText = "Use VS Code style smart animation strategy / 使用 VS Code 风格的智能动画策略。"
                        }
                        .bindSelected(state::enableSmartAnimation)
                    rowComment("Automatically choose animation strategy based on scroll distance / 根据滚动距离自动选择动画策略。")
                }.visibleIf(enableSmoothScroll.selected)
                
                lateinit var enableSegmentedAnimation: Cell<JBCheckBox>
                row {
                    enableSegmentedAnimation = checkBox("Enable segmented animation / 启用分段动画")
                        .applyToComponent {
                            toolTipText = "Use segmented animation for long distance scrolling / 长距离滚动使用分段动画。"
                        }
                        .bindSelected(state::enableSegmentedAnimation)
                    comment("Split long scrolling into multiple segments for better performance / 将长距离滚动分成多段以提升性能。")
                }.visibleIf(enableSmoothScroll.selected).visibleIf(enableSmartAnimation.selected)
                
                row {
                    spinner(100.0..2000.0, 50.0)
                        .bindValue(state::longScrollThreshold)
                    comment("Long scroll distance threshold (pixels) / 长距离滚动阈值（像素）。")
                }.visibleIf(enableSmoothScroll.selected).visibleIf(enableSmartAnimation.selected).visibleIf(enableSegmentedAnimation.selected)
            }

            @Suppress("DialogTitleCapitalization")
            group("Required Modifier(s) to Trigger / 触发修饰键", false) {
                row {
                    checkBox("Ctrl")
                        .bindSelected(state::requireCtrl)
                    checkBox("Alt")
                        .bindSelected(state::requireAlt)
                    checkBox("Shift")
                        .bindSelected(state::requireShift)

                    rowComment("If no modifiers are selected, it will always be enabled / 如果没有选择修饰键，将始终启用。")
                }
            }
        }
    }

}
