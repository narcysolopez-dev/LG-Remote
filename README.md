# LG Remote

Control remoto infrarrojo para minicomponentes LG (mando **AKB36638222**). Android 6+, Kotlin y Jetpack Compose.
Proyecto personal, no oficial y sin relación con LG.

## Instalar
Descarga el APK de la última [Release](../../releases). El teléfono necesita emisor IR.

## Señal
38 kHz, 32 bits: `dirección, dirección, comando, ~comando`, LSB primero.

| Perfil | Dirección | Cabecera (µs) |
|---|---|---|
| Minicomponente (predeterminado) | 0x10 | 4500 / 4500 |
| Alternativo | 0x2C | 9000 / 4500 |

## Fiabilidad de los códigos
No se encontró una captura publicada del AKB36638222. Los códigos vienen de capturas de otros equipos LG
en [Flipper-IRDB](https://github.com/Lucaslhm/Flipper-IRDB) (`CD_Players/LG/LG.ir`, `LFA-Serie.ir`,
`LG_DKS-6100Q.ir`, barras de sonido) y [irdb](https://github.com/probonopd/irdb) (`LG/*/44,44.csv`).

- **PLAY/PAUSE (0x04) y siguiente (0x07):** las fuentes no coinciden. Si salen cruzados, corrígelos en *Ajustes*.
- **AUTO DJ:** 0x8E por defecto; en *Ajustes* se elige entre 0x8E, 0x9E, 0x5E y 0x4E. Ojo: 0x4E es el mismo código que REPEAT en esta app, y 0x5E figura como DIMMER en otro equipo LG.
- El perfil alternativo mezcla códigos de varios equipos y no incluye REC.

## Firma
Para poder actualizar la app sin desinstalarla, crea una clave una sola vez y guárdala como secrets
(`Settings → Secrets and variables → Actions`):

```bash
keytool -genkeypair -keystore release.jks -alias lgremote -keyalg RSA -keysize 2048 -validity 10000
base64 -w0 release.jks
```

Secrets: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
Sin ellos, cada compilación usa una clave temporal distinta.
