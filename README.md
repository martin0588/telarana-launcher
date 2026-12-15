# Telaraña 🕷

Launcher propio para Chromecast con Google TV (Android TV), con estilo Spider-Man.

**[Probar la simulación web](https://martin0588.github.io/telarana-launcher/)**

![Pantalla principal](docs/pantalla.png)

## Características

- Pantalla de inicio con fila de **Favoritas** y cuadrícula de **Aplicaciones**.
- Fondo que va cambiando cada 30 s con fundido.
- Telaraña decorativa, reloj y acceso a Ajustes.
- Mantén pulsado OK sobre una app para añadirla o quitarla de Favoritas.
- **Temporizador para dormir** en la cabecera.
- **Salvapantallas** propio con fundidos y zoom lento (efecto Ken Burns).
- Servicio de accesibilidad que muestra Telaraña al pulsar el botón de inicio del mando.

## Configuración

Todo se ajusta en `/sdcard/Android/data/com.telarana.launcher/files/config.json`:

```json
{
  "titulo": "XxMartinxX",
  "acento": "#D91E2A",
  "fondo": "fondo.jpg",
  "fondoRotativo": true,
  "segundosFondo": 30,
  "oscurecer": 0.45,
  "columnas": 6,
  "favoritas": ["com.google.android.youtube.tv", "com.netflix.ninja"],
  "ocultas": []
}
```

Las imágenes del fondo rotativo y del salvapantallas van en la carpeta `salvapantallas/` junto a `config.json`.

## Compilar e instalar

Requiere JDK 17 y Android SDK 35. Funciona en Android TV 8.0 o superior.

```sh
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Luego en la tele: **Ajustes → Sistema → Accesibilidad → "Telaraña: botón de inicio"** y activar.

Proyecto personal sin relación con Marvel ni con Google.
