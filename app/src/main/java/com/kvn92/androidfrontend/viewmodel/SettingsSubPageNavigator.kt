package com.kvn92.androidfrontend.viewmodel

import com.kvn92.androidfrontend.core.input.ControllerCommand

/**
 * Active pane on the master-detail Emulator Profiles full-screen page.
 */
enum class EmulatorProfilesPaneFocus {
    CONSOLES,
    CORES
}

/**
 * Focus position inside a multi-field illustrated credential form (RomM, RA, ScreenScraper, SteamGridDB).
 */
sealed interface CredentialFormSlot {
    data class Field(val index: Int) : CredentialFormSlot
    data class EyeToggle(val index: Int) : CredentialFormSlot
    data object ClearButton : CredentialFormSlot
    data object SaveButton : CredentialFormSlot
}

data class CredentialFormNavStep(
    val nextSlot: CredentialFormSlot,
    val hitBoundary: Boolean = false,
    val activatedSlot: CredentialFormSlot? = null
)

/**
 * Pure controller navigation reducer for 1..N field illustrated credential forms with optional
 * per-field secret eye toggles and an optional Clear button beside the primary Save button.
 */
object CredentialFormNavigator {
    fun step(
        current: CredentialFormSlot,
        command: ControllerCommand,
        fieldCount: Int,
        maskedFieldIndices: Set<Int>,
        hasClear: Boolean
    ): CredentialFormNavStep {
        val lastField = (fieldCount - 1).coerceAtLeast(0)
        return when (command) {
            ControllerCommand.MOVE_UP,
            ControllerCommand.RIGHT_STICK_UP -> when (current) {
                is CredentialFormSlot.Field -> if (current.index <= 0) {
                    CredentialFormNavStep(current, hitBoundary = true)
                } else {
                    CredentialFormNavStep(CredentialFormSlot.Field(current.index - 1))
                }
                is CredentialFormSlot.EyeToggle -> if (current.index <= 0) {
                    CredentialFormNavStep(current, hitBoundary = true)
                } else {
                    CredentialFormNavStep(CredentialFormSlot.Field(current.index - 1))
                }
                CredentialFormSlot.ClearButton,
                CredentialFormSlot.SaveButton -> CredentialFormNavStep(CredentialFormSlot.Field(lastField))
            }

            ControllerCommand.MOVE_DOWN,
            ControllerCommand.RIGHT_STICK_DOWN -> when (current) {
                is CredentialFormSlot.Field -> if (current.index < lastField) {
                    CredentialFormNavStep(CredentialFormSlot.Field(current.index + 1))
                } else {
                    CredentialFormNavStep(CredentialFormSlot.SaveButton)
                }
                is CredentialFormSlot.EyeToggle -> if (current.index < lastField) {
                    CredentialFormNavStep(CredentialFormSlot.Field(current.index + 1))
                } else {
                    CredentialFormNavStep(CredentialFormSlot.SaveButton)
                }
                CredentialFormSlot.ClearButton,
                CredentialFormSlot.SaveButton -> CredentialFormNavStep(current, hitBoundary = true)
            }

            ControllerCommand.MOVE_RIGHT,
            ControllerCommand.RIGHT_STICK_RIGHT -> when (current) {
                is CredentialFormSlot.Field -> if (current.index in maskedFieldIndices) {
                    CredentialFormNavStep(CredentialFormSlot.EyeToggle(current.index))
                } else {
                    CredentialFormNavStep(current, hitBoundary = true)
                }
                CredentialFormSlot.ClearButton -> CredentialFormNavStep(CredentialFormSlot.SaveButton)
                is CredentialFormSlot.EyeToggle,
                CredentialFormSlot.SaveButton -> CredentialFormNavStep(current, hitBoundary = true)
            }

            ControllerCommand.MOVE_LEFT,
            ControllerCommand.RIGHT_STICK_LEFT -> when (current) {
                is CredentialFormSlot.EyeToggle -> CredentialFormNavStep(CredentialFormSlot.Field(current.index))
                CredentialFormSlot.SaveButton -> if (hasClear) {
                    CredentialFormNavStep(CredentialFormSlot.ClearButton)
                } else {
                    CredentialFormNavStep(current, hitBoundary = true)
                }
                is CredentialFormSlot.Field,
                CredentialFormSlot.ClearButton -> CredentialFormNavStep(current, hitBoundary = true)
            }

            ControllerCommand.CONFIRM -> CredentialFormNavStep(current, activatedSlot = current)
            else -> CredentialFormNavStep(current)
        }
    }
}

/**
 * Focus position inside the two-column Add Custom Emulator full-screen builder.
 */
enum class CustomEmulatorBuilderPane {
    FORM,
    INSTALLED_APPS
}

enum class CustomEmulatorFormField {
    PLATFORM_STEPPER,
    DISPLAY_NAME,
    PACKAGE_NAME,
    ACTIVITY_NAME,
    INTENT_ACTION,
    ROM_EXTRA_KEY,
    SET_DEFAULT_SWITCH,
    SAVE_BUTTON
}

data class CustomEmulatorNavState(
    val pane: CustomEmulatorBuilderPane = CustomEmulatorBuilderPane.FORM,
    val formField: CustomEmulatorFormField = CustomEmulatorFormField.PLATFORM_STEPPER,
    val appIndex: Int = 0
)

data class CustomEmulatorNavStep(
    val nextState: CustomEmulatorNavState,
    val hitBoundary: Boolean = false,
    val stepPlatformDelta: Int = 0,
    val activated: Boolean = false
)

object CustomEmulatorFormNavigator {
    fun step(
        current: CustomEmulatorNavState,
        command: ControllerCommand,
        installedAppCount: Int
    ): CustomEmulatorNavStep {
        val fields = CustomEmulatorFormField.entries
        return when (current.pane) {
            CustomEmulatorBuilderPane.FORM -> {
                val idx = fields.indexOf(current.formField).coerceAtLeast(0)
                when (command) {
                    ControllerCommand.MOVE_UP,
                    ControllerCommand.RIGHT_STICK_UP -> if (idx <= 0) {
                        CustomEmulatorNavStep(current, hitBoundary = true)
                    } else {
                        CustomEmulatorNavStep(current.copy(formField = fields[idx - 1]))
                    }

                    ControllerCommand.MOVE_DOWN,
                    ControllerCommand.RIGHT_STICK_DOWN -> if (idx >= fields.lastIndex) {
                        CustomEmulatorNavStep(current, hitBoundary = true)
                    } else {
                        CustomEmulatorNavStep(current.copy(formField = fields[idx + 1]))
                    }

                    ControllerCommand.MOVE_LEFT,
                    ControllerCommand.RIGHT_STICK_LEFT -> if (current.formField == CustomEmulatorFormField.PLATFORM_STEPPER) {
                        CustomEmulatorNavStep(current, stepPlatformDelta = -1)
                    } else {
                        CustomEmulatorNavStep(current, hitBoundary = true)
                    }

                    ControllerCommand.MOVE_RIGHT,
                    ControllerCommand.RIGHT_STICK_RIGHT -> when {
                        current.formField == CustomEmulatorFormField.PLATFORM_STEPPER -> {
                            CustomEmulatorNavStep(current, stepPlatformDelta = 1)
                        }
                        installedAppCount > 0 -> {
                            CustomEmulatorNavStep(
                                current.copy(
                                    pane = CustomEmulatorBuilderPane.INSTALLED_APPS,
                                    appIndex = current.appIndex.coerceIn(0, installedAppCount - 1)
                                )
                            )
                        }
                        else -> CustomEmulatorNavStep(current, hitBoundary = true)
                    }

                    ControllerCommand.CONFIRM -> CustomEmulatorNavStep(current, activated = true)
                    else -> CustomEmulatorNavStep(current)
                }
            }

            CustomEmulatorBuilderPane.INSTALLED_APPS -> {
                if (installedAppCount <= 0) {
                    return CustomEmulatorNavStep(current.copy(pane = CustomEmulatorBuilderPane.FORM))
                }
                val safeIdx = current.appIndex.coerceIn(0, installedAppCount - 1)
                when (command) {
                    ControllerCommand.MOVE_UP,
                    ControllerCommand.RIGHT_STICK_UP -> if (safeIdx <= 0) {
                        CustomEmulatorNavStep(current, hitBoundary = true)
                    } else {
                        CustomEmulatorNavStep(current.copy(appIndex = safeIdx - 1))
                    }

                    ControllerCommand.MOVE_DOWN,
                    ControllerCommand.RIGHT_STICK_DOWN -> if (safeIdx >= installedAppCount - 1) {
                        CustomEmulatorNavStep(current, hitBoundary = true)
                    } else {
                        CustomEmulatorNavStep(current.copy(appIndex = safeIdx + 1))
                    }

                    ControllerCommand.MOVE_LEFT,
                    ControllerCommand.RIGHT_STICK_LEFT -> CustomEmulatorNavStep(
                        current.copy(pane = CustomEmulatorBuilderPane.FORM)
                    )

                    ControllerCommand.MOVE_RIGHT,
                    ControllerCommand.RIGHT_STICK_RIGHT -> CustomEmulatorNavStep(current, hitBoundary = true)

                    ControllerCommand.CONFIRM -> CustomEmulatorNavStep(current, activated = true)
                    else -> CustomEmulatorNavStep(current)
                }
            }
        }
    }
}

/**
 * Focus navigation for the two-column Save Folders full-screen page.
 */
enum class SaveFoldersPane {
    SUMMARY_ACTIONS,
    FOLDERS_LIST
}

data class SaveFoldersNavState(
    val pane: SaveFoldersPane = SaveFoldersPane.FOLDERS_LIST,
    val leftIndex: Int = 0, // 0 = Bundle JSON switch, 1 = Export ZIP, 2 = Restore ZIP
    val rightIndex: Int = 0 // 0 = + Add Folder, 1..N = folder Remove buttons
)

data class SaveFoldersNavStep(
    val nextState: SaveFoldersNavState,
    val hitBoundary: Boolean = false,
    val activated: Boolean = false
)

object SaveFoldersPageNavigator {
    private const val LEFT_MAX_INDEX = 2

    fun step(
        current: SaveFoldersNavState,
        command: ControllerCommand,
        folderCount: Int
    ): SaveFoldersNavStep {
        val rightMax = folderCount.coerceAtLeast(0)
        return when (current.pane) {
            SaveFoldersPane.SUMMARY_ACTIONS -> {
                val idx = current.leftIndex.coerceIn(0, LEFT_MAX_INDEX)
                when (command) {
                    ControllerCommand.MOVE_UP,
                    ControllerCommand.RIGHT_STICK_UP -> if (idx <= 0) {
                        SaveFoldersNavStep(current, hitBoundary = true)
                    } else {
                        SaveFoldersNavStep(current.copy(leftIndex = idx - 1))
                    }
                    ControllerCommand.MOVE_DOWN,
                    ControllerCommand.RIGHT_STICK_DOWN -> if (idx >= LEFT_MAX_INDEX) {
                        SaveFoldersNavStep(current, hitBoundary = true)
                    } else {
                        SaveFoldersNavStep(current.copy(leftIndex = idx + 1))
                    }
                    ControllerCommand.MOVE_RIGHT,
                    ControllerCommand.RIGHT_STICK_RIGHT -> SaveFoldersNavStep(
                        current.copy(
                            pane = SaveFoldersPane.FOLDERS_LIST,
                            rightIndex = current.rightIndex.coerceIn(0, rightMax)
                        )
                    )
                    ControllerCommand.MOVE_LEFT,
                    ControllerCommand.RIGHT_STICK_LEFT -> SaveFoldersNavStep(current, hitBoundary = true)
                    ControllerCommand.CONFIRM -> SaveFoldersNavStep(current, activated = true)
                    else -> SaveFoldersNavStep(current)
                }
            }

            SaveFoldersPane.FOLDERS_LIST -> {
                val idx = current.rightIndex.coerceIn(0, rightMax)
                when (command) {
                    ControllerCommand.MOVE_UP,
                    ControllerCommand.RIGHT_STICK_UP -> if (idx <= 0) {
                        SaveFoldersNavStep(current, hitBoundary = true)
                    } else {
                        SaveFoldersNavStep(current.copy(rightIndex = idx - 1))
                    }
                    ControllerCommand.MOVE_DOWN,
                    ControllerCommand.RIGHT_STICK_DOWN -> if (idx >= rightMax) {
                        SaveFoldersNavStep(current, hitBoundary = true)
                    } else {
                        SaveFoldersNavStep(current.copy(rightIndex = idx + 1))
                    }
                    ControllerCommand.MOVE_LEFT,
                    ControllerCommand.RIGHT_STICK_LEFT -> SaveFoldersNavStep(
                        current.copy(pane = SaveFoldersPane.SUMMARY_ACTIONS)
                    )
                    ControllerCommand.MOVE_RIGHT,
                    ControllerCommand.RIGHT_STICK_RIGHT -> SaveFoldersNavStep(current, hitBoundary = true)
                    ControllerCommand.CONFIRM -> SaveFoldersNavStep(current, activated = true)
                    else -> SaveFoldersNavStep(current)
                }
            }
        }
    }
}
