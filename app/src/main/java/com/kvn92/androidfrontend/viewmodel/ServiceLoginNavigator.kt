package com.kvn92.androidfrontend.viewmodel

import com.kvn92.androidfrontend.core.input.ControllerCommand

/**
 * Interactive controller focus slots on signed-out split login screens (RomM & RetroAchievements).
 */
enum class ServiceLoginFocusSlot {
    PRIMARY_FIELD,
    SECRET_FIELD,
    SECRET_EYE_TOGGLE,
    CONNECT_BUTTON
}

/**
 * Result of stepping controller navigation inside a signed-out service login form.
 */
data class ServiceLoginNavStep(
    val nextSlot: ServiceLoginFocusSlot,
    val hitBoundary: Boolean = false,
    val activatedSlot: ServiceLoginFocusSlot? = null
)

/**
 * Pure Kotlin controller focus reducer for the 4-slot split login card:
 * - Up/Down cycles Primary Field <-> Secret Field <-> Connect Button
 * - Right from Secret Field hops to the Show/Hide Eye Toggle (Left returns)
 * - Confirm (A) activates the currently focused slot
 */
object ServiceLoginNavigator {
    fun step(
        current: ServiceLoginFocusSlot,
        command: ControllerCommand
    ): ServiceLoginNavStep = when (command) {
        ControllerCommand.MOVE_UP,
        ControllerCommand.RIGHT_STICK_UP -> when (current) {
            ServiceLoginFocusSlot.PRIMARY_FIELD -> ServiceLoginNavStep(current, hitBoundary = true)
            ServiceLoginFocusSlot.SECRET_FIELD,
            ServiceLoginFocusSlot.SECRET_EYE_TOGGLE -> ServiceLoginNavStep(ServiceLoginFocusSlot.PRIMARY_FIELD)
            ServiceLoginFocusSlot.CONNECT_BUTTON -> ServiceLoginNavStep(ServiceLoginFocusSlot.SECRET_FIELD)
        }
        ControllerCommand.MOVE_DOWN,
        ControllerCommand.RIGHT_STICK_DOWN -> when (current) {
            ServiceLoginFocusSlot.PRIMARY_FIELD -> ServiceLoginNavStep(ServiceLoginFocusSlot.SECRET_FIELD)
            ServiceLoginFocusSlot.SECRET_FIELD,
            ServiceLoginFocusSlot.SECRET_EYE_TOGGLE -> ServiceLoginNavStep(ServiceLoginFocusSlot.CONNECT_BUTTON)
            ServiceLoginFocusSlot.CONNECT_BUTTON -> ServiceLoginNavStep(current, hitBoundary = true)
        }
        ControllerCommand.MOVE_RIGHT,
        ControllerCommand.RIGHT_STICK_RIGHT -> when (current) {
            ServiceLoginFocusSlot.SECRET_FIELD -> ServiceLoginNavStep(ServiceLoginFocusSlot.SECRET_EYE_TOGGLE)
            else -> ServiceLoginNavStep(current, hitBoundary = true)
        }
        ControllerCommand.MOVE_LEFT,
        ControllerCommand.RIGHT_STICK_LEFT -> when (current) {
            ServiceLoginFocusSlot.SECRET_EYE_TOGGLE -> ServiceLoginNavStep(ServiceLoginFocusSlot.SECRET_FIELD)
            else -> ServiceLoginNavStep(current, hitBoundary = true)
        }
        ControllerCommand.CONFIRM -> ServiceLoginNavStep(current, activatedSlot = current)
        else -> ServiceLoginNavStep(current)
    }
}
