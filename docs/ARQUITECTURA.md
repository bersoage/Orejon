# Orejón: arquitectura propuesta

**Propuesta, no decidida.** Se confirma con Ber antes de programar. Lo que dice «probar» hay que verificarlo en el teléfono real:
el ruteo de audio en Android cambia según la marca y la versión.

## 1. Stack
- Kotlin, Jetpack Compose (Material 3), un solo módulo `app`.
- Paquete: `app.orejon`. `minSdk` **28** (por `DynamicsProcessing`), `targetSdk` el último estable. **[decidir]** en PENDIENTES.
- Audio en **Kotlin con `AudioRecord` + `AudioTrack`** para la beta 1. Si la latencia no alcanza, pasar el motor a **Oboe (C++, AAudio)**.
  Arrancar simple y medir antes de meter NDK.

## 2. Motor de audio (`audio/Engine`)
Un hilo de prioridad alta (`THREAD_PRIORITY_URGENT_AUDIO`) que hace: leer bloque → procesar → escribir bloque.

- **Entrada:** `AudioRecord`, PCM 16 bit o float, mono, 48 kHz (o la nativa del dispositivo: `AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE`).
  - Fuente `VOICE_RECOGNITION` o `MIC` para el teléfono (probar cuál suena mejor; `UNPROCESSED` si se quiere el crudo).
  - Bloques chicos: `PROPERTY_OUTPUT_FRAMES_PER_BUFFER` (típico 96 a 256 muestras).
- **Salida:** `AudioTrack` en modo `PERFORMANCE_MODE_LOW_LATENCY`, `USAGE_MEDIA` (o `USAGE_ASSISTANCE_ACCESSIBILITY`: probar cuál rutea mejor), estéreo para el balance.
- **Elegir dispositivo:** `AudioRecord.setPreferredDevice()` y `AudioTrack.setPreferredDevice()` con el `AudioDeviceInfo` elegido.
  Escuchar `AudioDeviceCallback` para enchufes y desenchufes.
- **Cadena de procesamiento (en este orden):**
  1. Efectos del sistema sobre la sesión de `AudioRecord`: `NoiseSuppressor`, `AutomaticGainControl` (si `isAvailable()`).
  2. Filtro pasa altos (~100 Hz) para sacar el retumbe y el viento.
  3. Ganancia (amplificación).
  4. Balance L/R.
  5. En la sesión de salida: `DynamicsProcessing` (API 28) con EQ por bandas + **limitador** (el limitador va siempre).
  - Alternativa si `DynamicsProcessing` da problemas en Xiaomi: EQ con biquads propios en el hilo de audio + limitador propio (es poco código).
- **Rampa** de volumen de 0 a lo configurado en ~300 ms al arrancar.
- **Detección de acople** (solo con salida por parlante): si aparece un tono sostenido fuerte, bajar ganancia y avisar.

## 3. Bluetooth como micrófono
- Android 12+ (API 31): `AudioManager.setCommunicationDevice(dispositivo SCO o BLE)` + `MODE_IN_COMMUNICATION`.
  Antes de 12: `startBluetoothSco()` y esperar `SCO_AUDIO_STATE_CONNECTED`.
- Pide `BLUETOOTH_CONNECT` (API 31+).
- **Trampa conocida:** al abrir el SCO, Android suele mandar también la **salida** al auricular Bluetooth.
  Hay que **probar** si con `setPreferredDevice` en el `AudioTrack` la salida se queda en los auriculares con cable.
  Si no se puede en el Xiaomi, documentarlo y avisar en la app.
- LE Audio (API 33+): `TYPE_BLE_HEADSET`, mejor calidad. Preferirlo si aparece.
- Al parar: `clearCommunicationDevice()` / `stopBluetoothSco()` y volver a `MODE_NORMAL`. **Siempre**, también si se cae.

## 4. Servicio y arranque
- `ListenService`: servicio en primer plano, `foregroundServiceType="microphone"`. Permisos: `RECORD_AUDIO`,
  `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MICROPHONE`, `POST_NOTIFICATIONS`, `BLUETOOTH_CONNECT`.
- **Ojo Android 14+:** un servicio de micrófono solo puede arrancar con la app visible.
  - Mosaico del panel rápido (`TileService`): abrir una actividad transparente con `startActivityAndCollapse` y arrancar desde ahí. Probar.
  - Lo mismo para widget y accesos directos.
- Notificación con «Parar», el dispositivo de entrada/salida y el volumen.

## 5. Subtítulos en vivo
El problema: el reconocedor de Google corre en otro proceso y **no puede usar el micrófono a la vez que nosotros** (el segundo queda silenciado).
Opciones, de mejor a peor:
1. **Android 13+:** `SpeechRecognizer` (preferir `createOnDeviceSpeechRecognizer`, API 31) pasándole **nuestro propio audio** con
   `RecognizerIntent.EXTRA_AUDIO_SOURCE` (un `ParcelFileDescriptor` con el PCM). Así el mismo audio va a la oreja y al texto. **Recomendada.**
2. **Vosk** (modelo offline, ~50 MB en español), alimentado con nuestro buffer. Anda en cualquier versión y sin Google, pero agranda el APK
   o hay que bajar el modelo aparte.
3. Plan C: modo «solo subtítulos» que suelta el micrófono y deja que lo use el reconocedor.
- Reinicio automático cuando el reconocedor corta por silencio (lo hace seguido).
- Nunca mandar audio a internet sin que Ber lo elija.

## 6. Datos
- Ajustes en DataStore (Preferences): entrada, salida, volumen, tope, EQ, atajo, idioma, tamaño de letra.
- Nada más se guarda.

## 7. Publicación (igual que las otras apps)
- GitHub Actions compila en cada push a `main`. Número de beta = cantidad de releases `beta-*` + 1.
- Publica `Orejon-beta-N.apk` y `Orejon.apk` (nombre fijo) en la Release `beta-N`, marcada como latest.
- Firma: keystore propio **fuera del repo**, en secretos del repo (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`).
  Copiar el esquema de `bersoage/FlareBelt` (`.github/workflows/build.yml`, con `concurrency`).
- Actualizador dentro de la app: igual que FlareBelt (consulta la release latest y ofrece instalar).
- Link fijo: `https://github.com/bersoage/Orejon/releases/latest/download/Orejon.apk`

## 8. Orden sugerido de betas (proponérselo a Ber)
1. **Beta 1:** esqueleto, firma, actualizador, Acerca de. Botón ESCUCHAR con mic del teléfono → auriculares. Volumen con tope, rampa, limitador. Servicio en primer plano.
2. **Beta 2:** elegir entrada y salida, micrófono Bluetooth (SCO y LE Audio), avisos de atraso y acople.
3. **Beta 3:** reducción de ruido, ganancia automática, EQ de 5 bandas y atajos, balance.
4. **Beta 4:** subtítulos en vivo.
5. **Beta 5:** mosaico del panel rápido, accesos directos, guía de batería para HyperOS.
6. Después: perfil por audiograma, widget, Oboe si hace falta, 13 idiomas completos.
