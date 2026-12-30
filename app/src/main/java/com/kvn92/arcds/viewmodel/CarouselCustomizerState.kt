package com.kvn92.arcds.viewmodel

import com.kvn92.arcds.data.model.CarouselAnimationStyle
import com.kvn92.arcds.data.model.CarouselCardAspect
import com.kvn92.arcds.data.model.CarouselControlId
import com.kvn92.arcds.data.model.CarouselCustomizationConfig
import com.kvn92.arcds.data.model.CarouselIdleEffect
import com.kvn92.arcds.data.model.CarouselProfileTarget
import com.kvn92.arcds.data.model.CarouselStarterPreset
import com.kvn92.arcds.data.model.CarouselTiltDirection
import com.kvn92.arcds.ui.components.CarouselDynamicMath
import kotlin.math.roundToInt

enum class CarouselStudioSection(val title: String) {
    PROFILE_AND_PRESETS("Profile & Starter Presets"),
    MOTION_AND_FEEL("Animations & Idle Feel"),
    SCALE_AND_SHAPE("Scale & Card Shape"),
    GEOMETRY_AND_SPACING("3D Geometry & Spacing"),
    LIGHTING_AND_BACKDROP("Lighting & Backdrop")
}

/**
 * Focusable interactive rows inside the 3D Carousel Customizer Studio.
 * Ordering defines D-Pad Up/Down navigation flow across both Single-Screen and Dual-Screen layouts.
 */
enum class CarouselStudioRow(
    val section: CarouselStudioSection,
    val label: String,
    val controlId: CarouselControlId? = null
) {
    PROFILE_TARGET(CarouselStudioSection.PROFILE_AND_PRESETS, "Screen Profile"),
    STARTER_PRESET(CarouselStudioSection.PROFILE_AND_PRESETS, "Starter Preset"),

    SCROLL_ANIMATION(CarouselStudioSection.MOTION_AND_FEEL, "Scroll Animation", CarouselControlId.ANIMATION_STYLE),
    IDLE_EFFECT(CarouselStudioSection.MOTION_AND_FEEL, "Hero Idle Effect", CarouselControlId.IDLE_EFFECT),
    ANIMATION_SPEED(CarouselStudioSection.MOTION_AND_FEEL, "Animation Speed", CarouselControlId.ANIMATION_SPEED),

    HERO_SCALE(CarouselStudioSection.SCALE_AND_SHAPE, "Focused Hero Size", CarouselControlId.HERO_SCALE),
    UNFOCUSED_SCALE(CarouselStudioSection.SCALE_AND_SHAPE, "Unfocused Card Size", CarouselControlId.UNFOCUSED_SCALE),
    CARD_ASPECT(CarouselStudioSection.SCALE_AND_SHAPE, "Card Shape & Aspect", CarouselControlId.CARD_ASPECT),
    SPLIT_BALANCE(CarouselStudioSection.SCALE_AND_SHAPE, "Single-Screen Split", CarouselControlId.SINGLE_SCREEN_SPLIT),

    TILT_DIRECTION(CarouselStudioSection.GEOMETRY_AND_SPACING, "3D Tilt Direction", CarouselControlId.TILT_DIRECTION),
    TILT_ANGLE(CarouselStudioSection.GEOMETRY_AND_SPACING, "3D Tilt Angle", CarouselControlId.TILT_ANGLE),
    OVERLAP_GAP(CarouselStudioSection.GEOMETRY_AND_SPACING, "Card Overlap / Gap", CarouselControlId.OVERLAP_SPACING),
    SLAB_THICKNESS(CarouselStudioSection.GEOMETRY_AND_SPACING, "3D Box Slab Depth", CarouselControlId.SLAB_THICKNESS),
    VISIBLE_CARDS(CarouselStudioSection.GEOMETRY_AND_SPACING, "Visible Neighbor Cards", CarouselControlId.VISIBLE_CARDS),
    INFINITE_LOOP(CarouselStudioSection.GEOMETRY_AND_SPACING, "Carousel Wrapping", CarouselControlId.INFINITE_LOOP),
    CORNER_RADIUS(CarouselStudioSection.GEOMETRY_AND_SPACING, "Corner Roundness", CarouselControlId.CORNER_RADIUS),

    MONOCHROME_FADE(CarouselStudioSection.LIGHTING_AND_BACKDROP, "Outer Monochrome Fade", CarouselControlId.MONOCHROME_FADE),
    PARALLAX_DEPTH(CarouselStudioSection.LIGHTING_AND_BACKDROP, "Card Parallax Depth", CarouselControlId.PARALLAX_DEPTH),
    HERO_RIM_GLOW(CarouselStudioSection.LIGHTING_AND_BACKDROP, "Hero Neon Rim Glow", CarouselControlId.HERO_RIM_GLOW),
    REFLECTION_SHADOW(CarouselStudioSection.LIGHTING_AND_BACKDROP, "Reflection & Shadow", CarouselControlId.REFLECTION_SHADOW),
    SPECULAR_SHEEN(CarouselStudioSection.LIGHTING_AND_BACKDROP, "Active Specular Sheen", CarouselControlId.SPECULAR_SHEEN),
    BACKDROP_BRIGHTNESS(CarouselStudioSection.LIGHTING_AND_BACKDROP, "Backdrop Color Wash", CarouselControlId.BACKDROP_BRIGHTNESS);

    companion object {
        fun visibleRows(profile: CarouselProfileTarget): List<CarouselStudioRow> =
            entries.filter { row ->
                profile == CarouselProfileTarget.SINGLE_SCREEN || row != SPLIT_BALANCE
            }
    }
}

enum class CarouselDiscardChoice(val label: String) {
    SAVE_AND_EXIT("Save & Exit"),
    DISCARD("Discard Changes"),
    KEEP_EDITING("Keep Editing")
}

/**
 * Draft-isolated UI state for the dedicated 3D Carousel Customizer Studio window.
 * Supports separate Single-Screen (Vertical) and Dual-Screen (Horizontal) profiles,
 * live before/after comparison, per-slider reset, and explicit Save / Discard confirmation.
 */
data class CarouselCustomizerUiState(
    val isOpen: Boolean = false,
    val editingProfile: CarouselProfileTarget = CarouselProfileTarget.SINGLE_SCREEN,
    val draftSingle: CarouselCustomizationConfig = CarouselCustomizationConfig.Default,
    val draftDual: CarouselCustomizationConfig = CarouselCustomizationConfig.Default,
    val savedSingle: CarouselCustomizationConfig = CarouselCustomizationConfig.Default,
    val savedDual: CarouselCustomizationConfig = CarouselCustomizationConfig.Default,
    val isComparingSaved: Boolean = false,
    val focusedRow: CarouselStudioRow = CarouselStudioRow.STARTER_PRESET,
    val previewFocusedIndex: Int = 0,
    val previewItemCount: Int = 9,
    val previewSpinTick: Long = 0L,
    val showDiscardDialog: Boolean = false,
    val discardChoiceIndex: Int = 0,
    val statusNote: String = ""
) {
    val activeDraftConfig: CarouselCustomizationConfig
        get() = when (editingProfile) {
            CarouselProfileTarget.SINGLE_SCREEN -> draftSingle
            CarouselProfileTarget.DUAL_SCREEN -> draftDual
        }

    val activeSavedConfig: CarouselCustomizationConfig
        get() = when (editingProfile) {
            CarouselProfileTarget.SINGLE_SCREEN -> savedSingle
            CarouselProfileTarget.DUAL_SCREEN -> savedDual
        }

    val displayedConfig: CarouselCustomizationConfig
        get() = if (isComparingSaved) activeSavedConfig else activeDraftConfig

    val isSingleDirty: Boolean
        get() = !draftSingle.visuallyEquals(savedSingle)

    val isDualDirty: Boolean
        get() = !draftDual.visuallyEquals(savedDual)

    val isDirty: Boolean
        get() = isSingleDirty || isDualDirty

    val activeProfileIsDirty: Boolean
        get() = when (editingProfile) {
            CarouselProfileTarget.SINGLE_SCREEN -> isSingleDirty
            CarouselProfileTarget.DUAL_SCREEN -> isDualDirty
        }

    val matchingPreset: CarouselStarterPreset?
        get() = activeDraftConfig.matchingPreset()

    val visibleRows: List<CarouselStudioRow>
        get() = CarouselStudioRow.visibleRows(editingProfile)

    val activeDiscardChoice: CarouselDiscardChoice
        get() = CarouselDiscardChoice.entries.getOrElse(discardChoiceIndex) { CarouselDiscardChoice.SAVE_AND_EXIT }
}

/**
 * Pure-Kotlin state transitions for the 3D Carousel Customizer Studio.
 */
object CarouselCustomizerReducer {

    fun open(
        savedSingle: CarouselCustomizationConfig,
        savedDual: CarouselCustomizationConfig,
        initialProfile: CarouselProfileTarget,
        previewItemCount: Int = 9
    ): CarouselCustomizerUiState {
        val cleanSingle = savedSingle.sanitized()
        val cleanDual = savedDual.sanitized()
        val safeCount = previewItemCount.coerceAtLeast(1)
        return CarouselCustomizerUiState(
            isOpen = true,
            editingProfile = initialProfile,
            draftSingle = cleanSingle,
            draftDual = cleanDual,
            savedSingle = cleanSingle,
            savedDual = cleanDual,
            isComparingSaved = false,
            focusedRow = CarouselStudioRow.STARTER_PRESET,
            previewFocusedIndex = (safeCount / 2).coerceIn(0, safeCount - 1),
            previewItemCount = safeCount,
            previewSpinTick = 0L,
            showDiscardDialog = false,
            discardChoiceIndex = 0,
            statusNote = ""
        )
    }

    fun selectProfile(
        state: CarouselCustomizerUiState,
        target: CarouselProfileTarget
    ): CarouselCustomizerUiState {
        if (state.editingProfile == target) return state
        val nextVisible = CarouselStudioRow.visibleRows(target)
        val safeRow = if (state.focusedRow in nextVisible) state.focusedRow else CarouselStudioRow.CARD_ASPECT
        return state.copy(
            editingProfile = target,
            focusedRow = safeRow,
            isComparingSaved = false,
            statusNote = "Editing ${target.shortLabel} (${target.orientationLabel}) profile"
        )
    }

    fun copyActiveToOtherProfile(state: CarouselCustomizerUiState): CarouselCustomizerUiState {
        val source = state.activeDraftConfig.sanitized()
        return when (state.editingProfile) {
            CarouselProfileTarget.SINGLE_SCREEN -> state.copy(
                draftDual = source.copy(
                    singleScreenCarouselWeight = state.draftDual.singleScreenCarouselWeight
                ).sanitized(),
                isComparingSaved = false,
                statusNote = "Copied Single-Screen tuning to Dual-Screen profile"
            )
            CarouselProfileTarget.DUAL_SCREEN -> state.copy(
                draftSingle = source.copy(
                    singleScreenCarouselWeight = state.draftSingle.singleScreenCarouselWeight
                ).sanitized(),
                isComparingSaved = false,
                statusNote = "Copied Dual-Screen tuning to Single-Screen profile"
            )
        }
    }

    fun updateActiveConfig(
        state: CarouselCustomizerUiState,
        transform: (CarouselCustomizationConfig) -> CarouselCustomizationConfig
    ): CarouselCustomizerUiState {
        val updated = transform(state.activeDraftConfig).sanitized()
        return when (state.editingProfile) {
            CarouselProfileTarget.SINGLE_SCREEN -> state.copy(
                draftSingle = updated,
                isComparingSaved = false
            )
            CarouselProfileTarget.DUAL_SCREEN -> state.copy(
                draftDual = updated,
                isComparingSaved = false
            )
        }
    }

    fun applyPreset(
        state: CarouselCustomizerUiState,
        preset: CarouselStarterPreset
    ): CarouselCustomizerUiState = updateActiveConfig(state) { current ->
        preset.config.copy(
            singleScreenCarouselWeight = if (state.editingProfile == CarouselProfileTarget.DUAL_SCREEN) {
                current.singleScreenCarouselWeight
            } else {
                preset.config.singleScreenCarouselWeight
            }
        )
    }.copy(statusNote = "Applied ${preset.displayName} preset")

    fun resetControl(
        state: CarouselCustomizerUiState,
        controlId: CarouselControlId
    ): CarouselCustomizerUiState = updateActiveConfig(state) { current ->
        current.resetControl(controlId)
    }.copy(statusNote = "Reset ${controlLabel(controlId)} to default")

    fun resetActiveProfile(state: CarouselCustomizerUiState): CarouselCustomizerUiState =
        updateActiveConfig(state) { CarouselCustomizationConfig.Default }
            .copy(statusNote = "Reset ${state.editingProfile.shortLabel} profile to defaults")

    fun moveFocus(state: CarouselCustomizerUiState, delta: Int): Pair<CarouselCustomizerUiState, Boolean> {
        val rows = state.visibleRows
        if (rows.isEmpty()) return state to false
        val idx = rows.indexOf(state.focusedRow).takeIf { it >= 0 } ?: 0
        val nextIdx = (idx + delta).coerceIn(0, rows.lastIndex)
        if (nextIdx == idx) return state to false
        return state.copy(focusedRow = rows[nextIdx]) to true
    }

    fun focusRow(state: CarouselCustomizerUiState, row: CarouselStudioRow): CarouselCustomizerUiState {
        val rows = state.visibleRows
        val safeRow = if (row in rows) row else rows.firstOrNull() ?: CarouselStudioRow.STARTER_PRESET
        return state.copy(focusedRow = safeRow)
    }

    fun stepPreview(
        state: CarouselCustomizerUiState,
        delta: Int,
        itemCount: Int = state.previewItemCount
    ): Pair<CarouselCustomizerUiState, Boolean> {
        val safeCount = itemCount.coerceAtLeast(1)
        val currentIdx = state.previewFocusedIndex.coerceIn(0, safeCount - 1)
        val nextIdx = CarouselDynamicMath.stepIndex(
            currentIndex = currentIdx,
            delta = delta,
            count = safeCount,
            infiniteLoop = state.displayedConfig.infiniteLoop
        )
        if (nextIdx == currentIdx) return state.copy(previewItemCount = safeCount) to false
        return state.copy(
            previewFocusedIndex = nextIdx,
            previewItemCount = safeCount,
            previewSpinTick = state.previewSpinTick + 1L
        ) to true
    }

    fun jumpPreview(
        state: CarouselCustomizerUiState,
        index: Int,
        itemCount: Int = state.previewItemCount,
        fireTick: Boolean = false
    ): CarouselCustomizerUiState {
        val safeCount = itemCount.coerceAtLeast(1)
        val clamped = if (state.displayedConfig.infiniteLoop) {
            ((index % safeCount) + safeCount) % safeCount
        } else {
            index.coerceIn(0, safeCount - 1)
        }
        return state.copy(
            previewFocusedIndex = clamped,
            previewItemCount = safeCount,
            previewSpinTick = if (fireTick) state.previewSpinTick + 1L else state.previewSpinTick
        )
    }

    fun setComparingSaved(
        state: CarouselCustomizerUiState,
        comparing: Boolean
    ): CarouselCustomizerUiState = state.copy(
        isComparingSaved = comparing,
        statusNote = if (comparing) "Comparing against saved layout" else ""
    )

    /**
     * Steps the currently focused studio row left (`forward = false`) or right (`forward = true`).
     * Returns `(updatedState, changed, shouldTriggerDemoSpin)`.
     */
    fun stepFocusedRow(
        state: CarouselCustomizerUiState,
        forward: Boolean
    ): Triple<CarouselCustomizerUiState, Boolean, Boolean> {
        val dir = if (forward) 1 else -1
        val current = state.activeDraftConfig

        return when (state.focusedRow) {
            CarouselStudioRow.PROFILE_TARGET -> {
                val target = if (state.editingProfile == CarouselProfileTarget.SINGLE_SCREEN) {
                    CarouselProfileTarget.DUAL_SCREEN
                } else {
                    CarouselProfileTarget.SINGLE_SCREEN
                }
                Triple(selectProfile(state, target), true, false)
            }
            CarouselStudioRow.STARTER_PRESET -> {
                val presets = CarouselStarterPreset.entries
                val idx = state.matchingPreset?.let { presets.indexOf(it) } ?: -1
                val nextIdx = if (idx < 0) {
                    if (forward) 0 else presets.lastIndex
                } else {
                    (idx + dir + presets.size) % presets.size
                }
                Triple(applyPreset(state, presets[nextIdx]), true, true)
            }
            CarouselStudioRow.SCROLL_ANIMATION -> {
                val styles = CarouselAnimationStyle.entries
                val idx = styles.indexOf(current.animationStyle).coerceAtLeast(0)
                val next = styles[(idx + dir + styles.size) % styles.size]
                Triple(updateActiveConfig(state) { it.copy(animationStyle = next) }, true, true)
            }
            CarouselStudioRow.IDLE_EFFECT -> {
                val effects = CarouselIdleEffect.entries
                val idx = effects.indexOf(current.idleEffect).coerceAtLeast(0)
                val next = effects[(idx + dir + effects.size) % effects.size]
                Triple(updateActiveConfig(state) { it.copy(idleEffect = next) }, true, false)
            }
            CarouselStudioRow.ANIMATION_SPEED -> {
                val next = (((current.animationSpeed + dir * 0.10f) * 10f).roundToInt() / 10f)
                    .coerceIn(CarouselCustomizationConfig.MIN_ANIMATION_SPEED, CarouselCustomizationConfig.MAX_ANIMATION_SPEED)
                val changed = kotlin.math.abs(next - current.animationSpeed) > 0.001f
                Triple(updateActiveConfig(state) { it.copy(animationSpeed = next) }, changed, changed)
            }
            CarouselStudioRow.HERO_SCALE -> {
                val next = (((current.heroScale + dir * 0.05f) * 20f).roundToInt() / 20f)
                    .coerceIn(CarouselCustomizationConfig.MIN_HERO_SCALE, CarouselCustomizationConfig.MAX_HERO_SCALE)
                val changed = kotlin.math.abs(next - current.heroScale) > 0.001f
                Triple(updateActiveConfig(state) { it.copy(heroScale = next) }, changed, false)
            }
            CarouselStudioRow.UNFOCUSED_SCALE -> {
                val next = (((current.unfocusedScale + dir * 0.02f) * 50f).roundToInt() / 50f)
                    .coerceIn(CarouselCustomizationConfig.MIN_UNFOCUSED_SCALE, CarouselCustomizationConfig.MAX_UNFOCUSED_SCALE)
                val changed = kotlin.math.abs(next - current.unfocusedScale) > 0.001f
                Triple(updateActiveConfig(state) { it.copy(unfocusedScale = next) }, changed, false)
            }
            CarouselStudioRow.CARD_ASPECT -> {
                val values = CarouselCardAspect.entries
                val idx = values.indexOf(current.cardAspect).coerceAtLeast(0)
                val next = values[(idx + dir + values.size) % values.size]
                Triple(updateActiveConfig(state) { it.copy(cardAspect = next) }, true, false)
            }
            CarouselStudioRow.SPLIT_BALANCE -> {
                val next = (((current.singleScreenCarouselWeight + dir * 0.01f) * 100f).roundToInt() / 100f)
                    .coerceIn(CarouselCustomizationConfig.MIN_SPLIT_WEIGHT, CarouselCustomizationConfig.MAX_SPLIT_WEIGHT)
                val changed = kotlin.math.abs(next - current.singleScreenCarouselWeight) > 0.001f
                Triple(updateActiveConfig(state) { it.copy(singleScreenCarouselWeight = next) }, changed, false)
            }
            CarouselStudioRow.TILT_DIRECTION -> {
                val values = CarouselTiltDirection.entries
                val idx = values.indexOf(current.tiltDirection).coerceAtLeast(0)
                val next = values[(idx + dir + values.size) % values.size]
                Triple(updateActiveConfig(state) { it.copy(tiltDirection = next) }, true, false)
            }
            CarouselStudioRow.TILT_ANGLE -> {
                val next = (current.tiltAngleDegrees + dir * 2f)
                    .coerceIn(CarouselCustomizationConfig.MIN_TILT_ANGLE, CarouselCustomizationConfig.MAX_TILT_ANGLE)
                val changed = kotlin.math.abs(next - current.tiltAngleDegrees) > 0.01f
                Triple(updateActiveConfig(state) { it.copy(tiltAngleDegrees = next) }, changed, false)
            }
            CarouselStudioRow.OVERLAP_GAP -> {
                val next = (current.overlapPercent + dir * 2f)
                    .coerceIn(CarouselCustomizationConfig.MIN_OVERLAP_PERCENT, CarouselCustomizationConfig.MAX_OVERLAP_PERCENT)
                val changed = kotlin.math.abs(next - current.overlapPercent) > 0.01f
                Triple(updateActiveConfig(state) { it.copy(overlapPercent = next) }, changed, false)
            }
            CarouselStudioRow.SLAB_THICKNESS -> {
                val next = (current.slabThicknessDp + dir * 1f)
                    .coerceIn(CarouselCustomizationConfig.MIN_SLAB_THICKNESS_DP, CarouselCustomizationConfig.MAX_SLAB_THICKNESS_DP)
                val changed = kotlin.math.abs(next - current.slabThicknessDp) > 0.01f
                Triple(updateActiveConfig(state) { it.copy(slabThicknessDp = next) }, changed, false)
            }
            CarouselStudioRow.VISIBLE_CARDS -> {
                val options = CarouselCustomizationConfig.VALID_VISIBLE_COUNTS
                val idx = options.indexOf(current.visibleCardCount).coerceAtLeast(0)
                val next = options[(idx + dir + options.size) % options.size]
                Triple(updateActiveConfig(state) { it.copy(visibleCardCount = next) }, true, false)
            }
            CarouselStudioRow.INFINITE_LOOP -> {
                Triple(updateActiveConfig(state) { it.copy(infiniteLoop = !it.infiniteLoop) }, true, false)
            }
            CarouselStudioRow.CORNER_RADIUS -> {
                val next = (current.cornerRadiusDp + dir * 1f)
                    .coerceIn(CarouselCustomizationConfig.MIN_CORNER_RADIUS_DP, CarouselCustomizationConfig.MAX_CORNER_RADIUS_DP)
                val changed = kotlin.math.abs(next - current.cornerRadiusDp) > 0.01f
                Triple(updateActiveConfig(state) { it.copy(cornerRadiusDp = next) }, changed, false)
            }
            CarouselStudioRow.MONOCHROME_FADE -> {
                Triple(updateActiveConfig(state) { it.copy(monochromeFadeOuter = !it.monochromeFadeOuter) }, true, false)
            }
            CarouselStudioRow.PARALLAX_DEPTH -> {
                val next = (current.parallaxDepthDp + dir * 2f)
                    .coerceIn(CarouselCustomizationConfig.MIN_PARALLAX_DEPTH_DP, CarouselCustomizationConfig.MAX_PARALLAX_DEPTH_DP)
                val changed = kotlin.math.abs(next - current.parallaxDepthDp) > 0.01f
                Triple(updateActiveConfig(state) { it.copy(parallaxDepthDp = next) }, changed, false)
            }
            CarouselStudioRow.HERO_RIM_GLOW -> {
                val next = (current.heroRimGlowPercent + dir * 10)
                    .coerceIn(CarouselCustomizationConfig.MIN_RIM_GLOW_PERCENT, CarouselCustomizationConfig.MAX_RIM_GLOW_PERCENT)
                val changed = next != current.heroRimGlowPercent
                Triple(updateActiveConfig(state) { it.copy(heroRimGlowPercent = next) }, changed, false)
            }
            CarouselStudioRow.REFLECTION_SHADOW -> {
                val next = (current.reflectionShadowPercent + dir * 10)
                    .coerceIn(CarouselCustomizationConfig.MIN_REFLECTION_SHADOW_PERCENT, CarouselCustomizationConfig.MAX_REFLECTION_SHADOW_PERCENT)
                val changed = next != current.reflectionShadowPercent
                Triple(updateActiveConfig(state) { it.copy(reflectionShadowPercent = next) }, changed, false)
            }
            CarouselStudioRow.SPECULAR_SHEEN -> {
                Triple(updateActiveConfig(state) { it.copy(activeSpecularSheen = !it.activeSpecularSheen) }, true, false)
            }
            CarouselStudioRow.BACKDROP_BRIGHTNESS -> {
                val next = (current.backdropBrightnessPercent + dir * 2)
                    .coerceIn(CarouselCustomizationConfig.MIN_BACKDROP_BRIGHTNESS_PERCENT, CarouselCustomizationConfig.MAX_BACKDROP_BRIGHTNESS_PERCENT)
                val changed = next != current.backdropBrightnessPercent
                Triple(updateActiveConfig(state) { it.copy(backdropBrightnessPercent = next) }, changed, false)
            }
        }
    }

    fun requestClose(state: CarouselCustomizerUiState): CarouselCustomizerUiState =
        if (!state.isDirty) {
            state.copy(isOpen = false, showDiscardDialog = false, isComparingSaved = false)
        } else {
            state.copy(showDiscardDialog = true, discardChoiceIndex = 0)
        }

    fun dismissDiscardDialog(state: CarouselCustomizerUiState): CarouselCustomizerUiState =
        state.copy(showDiscardDialog = false)

    fun stepDiscardChoice(state: CarouselCustomizerUiState, delta: Int): Pair<CarouselCustomizerUiState, Boolean> {
        val count = CarouselDiscardChoice.entries.size
        val next = (state.discardChoiceIndex + delta).coerceIn(0, count - 1)
        return if (next == state.discardChoiceIndex) state to false else state.copy(discardChoiceIndex = next) to true
    }

    fun discardAndClose(state: CarouselCustomizerUiState): CarouselCustomizerUiState =
        state.copy(
            isOpen = false,
            draftSingle = state.savedSingle,
            draftDual = state.savedDual,
            isComparingSaved = false,
            showDiscardDialog = false,
            statusNote = ""
        )

    fun markSavedAndClose(state: CarouselCustomizerUiState): CarouselCustomizerUiState =
        state.copy(
            isOpen = false,
            savedSingle = state.draftSingle.sanitized(),
            savedDual = state.draftDual.sanitized(),
            isComparingSaved = false,
            showDiscardDialog = false,
            statusNote = ""
        )

    private fun controlLabel(controlId: CarouselControlId): String =
        CarouselStudioRow.entries.firstOrNull { it.controlId == controlId }?.label ?: "Setting"
}
