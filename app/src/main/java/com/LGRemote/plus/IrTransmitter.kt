package com.LGRemote.plus

import android.content.Context
import android.hardware.ConsumerIrManager

/** Genera los patrones ON/OFF en microsegundos. Sin dependencias de Android. */
object LgIrEncoder {
    const val CARRIER_HZ = 38_000

    /** Periodo entre el inicio de una trama y el de la siguiente. */
    const val FRAME_PERIOD_MS = 108L

    private const val BIT_MARK = 560
    private const val ZERO_SPACE = 560
    private const val ONE_SPACE = 1690

    fun frame(profile: IrProfile, command: Int): IntArray {
        require(command in 0..0xFF) { "Comando fuera de rango: $command" }
        val bytes = intArrayOf(profile.address, profile.address, command, command xor 0xFF)
        val pattern = ArrayList<Int>(67)
        pattern.add(profile.headerMark)
        pattern.add(profile.headerSpace)
        for (byte in bytes) {
            for (bit in 0 until 8) {
                pattern.add(BIT_MARK)
                pattern.add(if ((byte shr bit) and 1 == 1) ONE_SPACE else ZERO_SPACE)
            }
        }
        pattern.add(BIT_MARK)
        return pattern.toIntArray()
    }

    /** Trama corta que se envía mientras el botón sigue presionado. */
    fun repeatFrame(profile: IrProfile): IntArray = when (profile) {
        IrProfile.HIFI -> intArrayOf(4500, 4500, BIT_MARK, ONE_SPACE, BIT_MARK)
        IrProfile.ALTERNATE -> intArrayOf(9000, 2250, BIT_MARK)
    }
}

class LgIrTransmitter(context: Context) {
    private val irManager =
        context.getSystemService(Context.CONSUMER_IR_SERVICE) as? ConsumerIrManager

    val hasEmitter: Boolean = irManager?.hasIrEmitter() == true

    /** Envía la trama completa. Devuelve false si no se pudo transmitir. */
    fun send(profile: IrProfile, command: Int): Boolean =
        transmit(LgIrEncoder.frame(profile, command))

    fun sendRepeat(profile: IrProfile): Boolean = transmit(LgIrEncoder.repeatFrame(profile))

    private fun transmit(pattern: IntArray): Boolean {
        val manager = irManager ?: return false
        if (!hasEmitter) return false
        // Algunos fabricantes lanzan excepciones desde su servicio IR.
        return runCatching { manager.transmit(LgIrEncoder.CARRIER_HZ, pattern) }.isSuccess
    }
}
