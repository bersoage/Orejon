# Orejón: decisiones abiertas

Preguntarle a Ber **antes** de implementar lo que toque cada punto. Formato numerado con la opción recomendada, así contesta rápido.
Cuando decida, anotar la respuesta acá (textual si se puede) y en la bitácora del hub.

1. **minSdk:** 28 (Android 9, permite `DynamicsProcessing`) — *recomendado* — o 26.
2. **Si se desconecta el auricular o el micrófono:** pausar y avisar — *recomendado* — o seguir con lo que haya (ojo: si sigue por el parlante, puede acoplar).
3. **Elegir entre varios micrófonos del teléfono:** no por ahora — *recomendado* — o sí.
4. **Reducción de ruido:** solo la del sistema en la beta 3 — *recomendado* — o además una propia más fuerte (RNNoise, más trabajo).
5. **Perfil por audiograma:** más adelante — *recomendado* — o ya. ¿Ber tiene su audiograma a mano?
6. **Subtítulos:** reconocedor del sistema con nuestro audio (Android 13+) — *recomendado* — o Vosk offline (APK más pesado).
   ¿Qué Android tiene el Xiaomi de Ber?
7. **Widget de un botón:** sí o no.
8. **Arrancar solo al conectar un auricular determinado:** sí o no.
9. **Diseño y marca:** ícono (¿una oreja?), colores, ¿maquetas antes de programar o directo?
10. **¿Recomendar las otras apps del combo** en Acerca de, como hacen G2B y Q'App entre sí? (Orejón no se integra con ninguna.)

## Provisorio en la beta 1 (Ber pidió «hacé la beta 1» antes de contestar las 10)
Se usó la opción recomendada en lo que tocaba la beta 1. Cambia si Ber decide otra cosa.
- 1: `minSdk` 28.
- 2: si se desconectan los auriculares, pausa y avisa (franja en pantalla, notificación y vibración).
- 9: diseño provisorio: tema oscuro/claro con acento naranja, ícono de una oreja con ondas, botón gigante con el anillo medidor.
- Sin auriculares no arranca (el parlante acopla; el modo parlante con detector de acople va en la beta 2).
- Fuente del micrófono: `VOICE_RECOGNITION` (desde la beta 2; en la 1 era `MIC`). Tope del limitador: -3 dBFS fijo. Volumen de -30 a +24 dB; tope por defecto 80 %.
- Idiomas: inglés y español; los otros 11, después.

## Preguntas para probar en el teléfono de Ber (no se pueden saber desde el código)
- ¿Con el micrófono Bluetooth abierto, la salida puede quedarse en auriculares con cable? (ARQUITECTURA §3)
- ¿Qué fuente suena mejor: `MIC`, `VOICE_RECOGNITION` o `UNPROCESSED`?
- ¿Cuánta latencia real hay con cable, USB-C y Bluetooth?
- ¿HyperOS deja arrancar el servicio desde el mosaico del panel rápido?
