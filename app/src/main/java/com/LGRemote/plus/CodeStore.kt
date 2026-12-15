package com.LGRemote.plus

import android.content.Context

/** Guarda el perfil elegido y los códigos que el usuario haya corregido. */
class CodeStore(context: Context) {
    private val prefs = context.getSharedPreferences("lg_remote", Context.MODE_PRIVATE)

    init {
        // Elimina únicamente los valores guardados por el antiguo escáner.
        val obsolete = IrProfile.entries.map { id(it, RemoteKey.AUTO_DJ) }.filter { prefs.contains(it) }
        if (obsolete.isNotEmpty()) {
            val editor = prefs.edit()
            obsolete.forEach { editor.remove(it) }
            editor.apply()
        }
    }

    var profile: IrProfile
        get() = IrProfile.entries.firstOrNull { it.name == prefs.getString("profile", null) }
            ?: IrProfile.HIFI
        set(value) = prefs.edit().putString("profile", value.name).apply()

    private fun id(profile: IrProfile, key: RemoteKey) = "${profile.name}.${key.name}"

    fun command(profile: IrProfile, key: RemoteKey): Int? {
        if (key == RemoteKey.AUTO_DJ) return key.defaultCommand(IrProfile.HIFI)
        val saved = prefs.getInt(id(profile, key), -1)
        return if (saved in 0..0xFF) saved else key.defaultCommand(profile)
    }

    fun save(profile: IrProfile, key: RemoteKey, command: Int) {
        if (key != RemoteKey.AUTO_DJ) prefs.edit().putInt(id(profile, key), command).apply()
    }

    fun reset(profile: IrProfile, key: RemoteKey) =
        prefs.edit().remove(id(profile, key)).apply()
}
