package com.kvn92.androidfrontend.viewmodel

import com.kvn92.androidfrontend.core.input.ControllerCommand

/**
 * Active pane on the master-detail Emulator Profiles full-screen page.
 */
enum class EmulatorProfilesPaneFocus {
    HEADER,
    CONSOLES,
    CORES
}

/** Last focusable index in the Emulator Profiles header (RA, Perf, Refresh Pack, Back). */
const val EMULATOR_HEADER_LAST_INDEX = 3

/**
 * Focusable action slots on the highlighted right-pane card in Emulator Profiles.
 */
enum class EmulatorCardSubAction {
    MAIN,
    SCREEN,
    REMOVE,
    GET,
    GET_RETROARCH
}

/**
 * Clean 9-brand folder grouping for the Emulator Profiles single-accordion left rail.
 */
enum class EmulatorBrandGroup(
    val label: String,
    val shortCode: String
) {
    NINTENDO("Nintendo", "NIN"),
    SONY("Sony", "SNY"),
    MICROSOFT("Microsoft", "MS"),
    SEGA("Sega", "SEG"),
    ATARI("Atari", "ATR"),
    SNK("SNK", "SNK"),
    NEC_BANDAI("NEC & Bandai", "NEC"),
    ARCADE_CLASSIC("Arcade & Classic", "ARC"),
    PC_COMPUTERS("PC & Computers", "PC");

    companion object {
        fun forConsole(consoleId: String, manufacturer: String = ""): EmulatorBrandGroup {
            val cid = consoleId.trim().lowercase().removePrefix("romm_")
            when (cid) {
                "nes", "snes", "n64", "gc", "wii", "wiiu", "switch", "switch2",
                "gb", "gbc", "gba", "nds", "dsi", "3ds", "fds", "virtualboy", "pokemini" ->
                    return NINTENDO
                "psx", "ps1", "ps2", "psp", "psvita", "ps3" ->
                    return SONY
                "xbox", "xbox360" ->
                    return MICROSOFT
                "sms", "genesis", "saturn", "dreamcast", "gamegear", "segacd", "sega32x", "sg1000" ->
                    return SEGA
                "atari2600", "atari5200", "atari7800", "atarilynx", "atarijaguar" ->
                    return ATARI
                "neogeo", "neogeocd", "ngp", "ngpc" ->
                    return SNK
                "pcengine", "pcenginecd", "wonderswan", "wonderswancolor" ->
                    return NEC_BANDAI
                "msx", "c64", "amiga", "dos", "windows", "scummvm" ->
                    return PC_COMPUTERS
                "arcade", "colecovision", "intellivision", "3do", "pico8" ->
                    return ARCADE_CLASSIC
            }
            val m = manufacturer.trim().lowercase()
            return when {
                "nintendo" in m -> NINTENDO
                "sony" in m -> SONY
                "ascii" in m || "commodore" in m || "scummvm" in m || m == "pc" -> PC_COMPUTERS
                "microsoft" in m -> MICROSOFT
                "sega" in m -> SEGA
                "atari" in m -> ATARI
                "snk" in m -> SNK
                "nec" in m || "bandai" in m -> NEC_BANDAI
                else -> ARCADE_CLASSIC
            }
        }
    }
}

sealed interface EmulatorRailEntry {
    data class BrandHeader(
        val brand: EmulatorBrandGroup,
        val consoleCount: Int,
        val installedCount: Int,
        val isExpanded: Boolean,
        val representativeConsoleId: String
    ) : EmulatorRailEntry

    data class ConsoleItem(
        val brand: EmulatorBrandGroup,
        val flatConsoleIndex: Int,
        val assignment: ConsoleEmulatorAssignment
    ) : EmulatorRailEntry
}

fun buildEmulatorRailEntries(
    rows: List<ConsoleEmulatorAssignment>,
    expandedBrand: EmulatorBrandGroup?
): List<EmulatorRailEntry> {
    if (rows.isEmpty()) return emptyList()
    val grouped = LinkedHashMap<EmulatorBrandGroup, MutableList<Pair<Int, ConsoleEmulatorAssignment>>>()
    rows.forEachIndexed { idx, row ->
        val brand = EmulatorBrandGroup.forConsole(row.consoleId, row.manufacturer)
        grouped.getOrPut(brand) { mutableListOf() }.add(idx to row)
    }
    return buildList {
        for (brand in EmulatorBrandGroup.entries) {
            val items = grouped[brand] ?: continue
            val isExpanded = brand == expandedBrand
            add(
                EmulatorRailEntry.BrandHeader(
                    brand = brand,
                    consoleCount = items.size,
                    installedCount = items.count { it.second.isInstalled },
                    isExpanded = isExpanded,
                    representativeConsoleId = items.first().second.consoleId
                )
            )
            if (isExpanded) {
                items.forEach { (flatIdx, row) ->
                    add(
                        EmulatorRailEntry.ConsoleItem(
                            brand = brand,
                            flatConsoleIndex = flatIdx,
                            assignment = row
                        )
                    )
                }
            }
        }
    }
}

fun resolveEmulatorCardSubActions(
    option: EmulatorOptionUi?,
    isRetroArchInstalled: Boolean,
    hasDualScreen: Boolean = true
): List<EmulatorCardSubAction> {
    if (option == null) return listOf(EmulatorCardSubAction.MAIN)
    return buildList {
        add(EmulatorCardSubAction.MAIN)
        if (hasDualScreen) {
            add(EmulatorCardSubAction.SCREEN)
        }
        if (option.isCustom) {
            add(EmulatorCardSubAction.REMOVE)
        } else if (!option.isInstalled) {
            if (option.isRetroArchCore && !isRetroArchInstalled) {
                add(EmulatorCardSubAction.GET_RETROARCH)
            } else if (!option.isRetroArchCore && !option.downloadUrl.isNullOrBlank()) {
                add(EmulatorCardSubAction.GET)
            }
        }
    }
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
