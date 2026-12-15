package com.LGRemote.plus

import android.content.Context

/** Guarda el perfil elegido y los códigos que el usuario haya corregido. */
class CodeStore(context: Context) {
    private val prefs = context.getSharedPreferences("lg_remote", Context.MODE_PRIVATE)

    var profile: IrProfile
        get() = IrProfile.entries.firstOrNull { it.name == prefs.getString("profile", null) }
            ?: IrProfile.HIFI
        set(value) = prefs.edit().putString("profile", value.name).apply()

    private fun id(profile: IrProfile, key: RemoteKey) = "${profile.name}.${key.name}"

    fun command(profile: IrProfile, key: RemoteKey): Int? {
        val saved = prefs.getInt(id(profile, key), -1)
        // La versión 1.0 permitía guardar 0x00 como AUTO DJ, que no hace nada.
        val placeholder = key == RemoteKey.AUTO_DJ && saved == 0
        return if (saved >= 0 && !placeholder) saved else key.defaultCommand(profile)
    }

    fun save(profile: IrProfile, key: RemoteKey, command: Int) =
        prefs.edit().putInt(id(profile, key), command).apply()

    fun reset(profile: IrProfile, key: RemoteKey) =
        prefs.edit().remove(id(profile, key)).apply()
}
