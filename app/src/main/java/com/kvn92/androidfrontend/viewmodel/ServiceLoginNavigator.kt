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

/**
 * Interactive controller focus slots for the 2-tab RomM login & settings screen.
 */
enum class RommLoginSlot {
    TAB_ACCOUNT,
    TAB_TOKEN,
    SERVER_URL,
    USERNAME,
    SECRET_FIELD,
    SECRET_EYE_TOGGLE,
    CLEAR_BUTTON,
    CONNECT_BUTTON
}

data class RommLoginNavStep(
    val nextSlot: RommLoginSlot,
    val nextAuthMode: com.kvn92.androidfrontend.data.model.RommAuthMode? = null,
    val hitBoundary: Boolean = false,
    val activatedSlot: RommLoginSlot? = null
)

/**
 * Pure Kotlin controller focus reducer for the RomM Account / API Token login form.
 */
object RommLoginNavigator {
    fun step(
        current: RommLoginSlot,
        command: ControllerCommand,
        authMode: com.kvn92.androidfrontend.data.model.RommAuthMode,
        hasClear: Boolean
    ): RommLoginNavStep = when (command) {
        ControllerCommand.PREV_HUB -> {
            val nextSlot = when (current) {
                RommLoginSlot.TAB_TOKEN -> RommLoginSlot.TAB_ACCOUNT
                else -> current
            }
            RommLoginNavStep(
                nextSlot = nextSlot,
                nextAuthMode = com.kvn92.androidfrontend.data.model.RommAuthMode.ACCOUNT
            )
        }
        ControllerCommand.NEXT_HUB -> {
            val nextSlot = when (current) {
                RommLoginSlot.TAB_ACCOUNT -> RommLoginSlot.TAB_TOKEN
                RommLoginSlot.USERNAME -> RommLoginSlot.SECRET_FIELD
                else -> current
            }
            RommLoginNavStep(
                nextSlot = nextSlot,
                nextAuthMode = com.kvn92.androidfrontend.data.model.RommAuthMode.API_TOKEN
            )
        }
        ControllerCommand.MOVE_UP,
        ControllerCommand.RIGHT_STICK_UP -> when (current) {
            RommLoginSlot.TAB_ACCOUNT, RommLoginSlot.TAB_TOKEN ->
                RommLoginNavStep(current, hitBoundary = true)
            RommLoginSlot.SERVER_URL ->
                RommLoginNavStep(
                    if (authMode == com.kvn92.androidfrontend.data.model.RommAuthMode.ACCOUNT) {
                        RommLoginSlot.TAB_ACCOUNT
                    } else {
                        RommLoginSlot.TAB_TOKEN
                    }
                )
            RommLoginSlot.USERNAME -> RommLoginNavStep(RommLoginSlot.SERVER_URL)
            RommLoginSlot.SECRET_FIELD, RommLoginSlot.SECRET_EYE_TOGGLE ->
                RommLoginNavStep(
                    if (authMode == com.kvn92.androidfrontend.data.model.RommAuthMode.ACCOUNT) {
                        RommLoginSlot.USERNAME
                    } else {
                        RommLoginSlot.SERVER_URL
                    }
                )
            RommLoginSlot.CLEAR_BUTTON, RommLoginSlot.CONNECT_BUTTON ->
                RommLoginNavStep(RommLoginSlot.SECRET_FIELD)
        }
        ControllerCommand.MOVE_DOWN,
        ControllerCommand.RIGHT_STICK_DOWN -> when (current) {
            RommLoginSlot.TAB_ACCOUNT, RommLoginSlot.TAB_TOKEN ->
                RommLoginNavStep(RommLoginSlot.SERVER_URL)
            RommLoginSlot.SERVER_URL ->
                RommLoginNavStep(
                    if (authMode == com.kvn92.androidfrontend.data.model.RommAuthMode.ACCOUNT) {
                        RommLoginSlot.USERNAME
                    } else {
                        RommLoginSlot.SECRET_FIELD
                    }
                )
            RommLoginSlot.USERNAME -> RommLoginNavStep(RommLoginSlot.SECRET_FIELD)
            RommLoginSlot.SECRET_FIELD, RommLoginSlot.SECRET_EYE_TOGGLE ->
                RommLoginNavStep(RommLoginSlot.CONNECT_BUTTON)
            RommLoginSlot.CLEAR_BUTTON, RommLoginSlot.CONNECT_BUTTON ->
                RommLoginNavStep(current, hitBoundary = true)
        }
        ControllerCommand.MOVE_LEFT,
        ControllerCommand.RIGHT_STICK_LEFT -> when (current) {
            RommLoginSlot.TAB_TOKEN -> RommLoginNavStep(
                nextSlot = RommLoginSlot.TAB_ACCOUNT,
                nextAuthMode = com.kvn92.androidfrontend.data.model.RommAuthMode.ACCOUNT
            )
            RommLoginSlot.SECRET_EYE_TOGGLE -> RommLoginNavStep(RommLoginSlot.SECRET_FIELD)
            RommLoginSlot.CONNECT_BUTTON -> {
                if (hasClear) RommLoginNavStep(RommLoginSlot.CLEAR_BUTTON)
                else RommLoginNavStep(current, hitBoundary = true)
            }
            else -> RommLoginNavStep(current, hitBoundary = true)
        }
        ControllerCommand.MOVE_RIGHT,
        ControllerCommand.RIGHT_STICK_RIGHT -> when (current) {
            RommLoginSlot.TAB_ACCOUNT -> RommLoginNavStep(
                nextSlot = RommLoginSlot.TAB_TOKEN,
                nextAuthMode = com.kvn92.androidfrontend.data.model.RommAuthMode.API_TOKEN
            )
            RommLoginSlot.SECRET_FIELD -> RommLoginNavStep(RommLoginSlot.SECRET_EYE_TOGGLE)
            RommLoginSlot.CLEAR_BUTTON -> RommLoginNavStep(RommLoginSlot.CONNECT_BUTTON)
            else -> RommLoginNavStep(current, hitBoundary = true)
        }
        ControllerCommand.CONFIRM -> when (current) {
            RommLoginSlot.TAB_ACCOUNT -> RommLoginNavStep(
                nextSlot = current,
                nextAuthMode = com.kvn92.androidfrontend.data.model.RommAuthMode.ACCOUNT,
                activatedSlot = current
            )
            RommLoginSlot.TAB_TOKEN -> RommLoginNavStep(
                nextSlot = current,
                nextAuthMode = com.kvn92.androidfrontend.data.model.RommAuthMode.API_TOKEN,
                activatedSlot = current
            )
            else -> RommLoginNavStep(current, activatedSlot = current)
        }
        else -> RommLoginNavStep(current)
    }
}
