package com.LGRemote.plus

/**
 * Trama de 32 bits: dirección, dirección, comando, comando invertido (cada byte LSB primero).
 * Cambia la cabecera y la trama de repetición según el perfil.
 */
enum class IrProfile(
    val label: String,
    val address: Int,
    val headerMark: Int,
    val headerSpace: Int,
) {
    /** Minicomponentes LG: dirección 0x10, cabecera 4500/4500 µs. */
    HIFI("Minicomponente (0x10)", 0x10, 4500, 4500),

    /** Barras de sonido y sistemas DVD LG: dirección 0x2C, NEC estándar 9000/4500 µs. */
    ALTERNATE("Alternativo (0x2C)", 0x2C, 9000, 4500),
}

/** Estado de cada código según las fuentes consultadas (ver README). */
enum class Confidence { LISTED, DOUBTFUL }

/** Bytes de comando de AUTO DJ según el modelo de minicomponente; el primero es el predeterminado. */
val AUTO_DJ_VARIANTS = listOf(0x8E, 0x9E, 0x5E, 0x4E)

enum class RemoteKey(
    val label: String,
    private val hifi: Int?,
    private val alternate: Int?,
    val confidence: Confidence = Confidence.LISTED,
    val repeats: Boolean = false,
) {
    POWER("POWER", 0x1E, 0x1E),
    SLEEP("SLEEP", 0xC2, 0xC2),
    EJECT("OPEN/CLOSE", 0x9A, 0x9A),

    FUNCTION("F (FUNCTION)", 0x03, 0x8A),
    SOUND_EFFECT("SOUND EFFECT", 0x40, 0x2F),
    INFO("INFO", 0x77, 0xA3),

    REPEAT("REPEAT", 0x4E, 0x4E),
    PLAY_PAUSE("PLAY/PAUSE", 0x04, 0x4F, Confidence.DOUBTFUL),
    STOP("STOP", 0x05, 0x05),
    PREVIOUS("ANTERIOR / TUNING −", 0x06, 0x06, repeats = true),
    NEXT("SIGUIENTE / TUNING +", 0x07, 0x07, Confidence.DOUBTFUL, repeats = true),

    FOLDER_UP("FOLDER/PRESET ▲", 0x13, 0x0C),
    FOLDER_DOWN("FOLDER/PRESET ▼", 0x12, 0x0D),
    PROGRAM("PROGRAM/MEMO.", 0x4D, 0x4D),
    MUTE("MUTE", 0x1F, 0x1F),
    VOLUME_UP("VOL +", 0x17, 0x17, repeats = true),
    VOLUME_DOWN("VOL −", 0x16, 0x16, repeats = true),

    AUTO_DJ("AUTO DJ", 0x8E, 0x8E, Confidence.DOUBTFUL),
    REC("REC", 0x15, null);

    fun defaultCommand(profile: IrProfile): Int? =
        if (profile == IrProfile.HIFI) hifi else alternate
}
