# Orejón: requisitos

Fuente de verdad de qué tiene que hacer la app. Si algo choca con otro doc, manda este.
Lo marcado **[decidir]** está en [PENDIENTES.md](PENDIENTES.md): preguntarle a Ber antes de implementarlo.

## 0. Para quién y para qué
- Usuario: **Ber, sordo, usuario de audífonos.** Lo usa cuando se olvidó los audífonos o se le quedaron sin pila.
- Situaciones: charla cara a cara, consulta médica, trámite en una ventanilla, la calle, una emergencia.
- Teléfono principal: Xiaomi con HyperOS (mata servicios en segundo plano: ver §9).

## 1. Escuchar en vivo (el corazón)
- **Un botón gigante: ESCUCHAR / PARAR.** Ocupa media pantalla. Desde que se toca hasta que suena: menos de 1 s.
- Medidor de nivel de entrada visible, para saber que está captando algo.
- **Latencia de punta a punta lo más baja posible.** Meta: menos de 50 ms con auriculares con cable o USB-C.
- Sigue andando con la pantalla apagada y con otra app adelante (servicio en primer plano + notificación con «Parar»).
- Si se desconecta el auricular o el micrófono, **no se cuelga**: avisa en pantalla (y vibra) y sigue con lo que haya, o se pausa. **[decidir]** cuál.

## 2. De dónde escucha (entrada)
- **Micrófono del teléfono** (por defecto). Si el teléfono tiene varios (abajo, arriba, atrás), poder elegir. **[decidir]** si vale la pena.
- **Micrófono de un auricular Bluetooth**, como «micrófono a distancia»: el auricular queda cerca del que habla.
  - Clásico (perfil de llamada, SCO): calidad de teléfono, 8 o 16 kHz. Alcanza para voces.
  - Bluetooth LE Audio (Android 13+, si el auricular lo soporta): mejor calidad. Usarlo si está.
- **Micrófono de auriculares con cable o USB-C**, si tienen.
- Selector simple con nombres entendibles («Teléfono», «Auricular Bluetooth: Galaxy Buds»), no tipos técnicos.

## 3. Por dónde sale (salida)
- **Auriculares con cable o USB-C:** recomendado, casi sin atraso.
- **Auriculares Bluetooth:** se avisa una vez que llegan con atraso (150 a 250 ms) y que eso complica leer los labios.
- **Parlante del teléfono:** se permite, con aviso de acople. Si detecta acople (chiflido), baja la ganancia sola.
- Caso especial: **entrada Bluetooth + salida Bluetooth del mismo auricular** no sirve (escucharías lo que tenés en la oreja). Avisar.

## 4. Mejoras de sonido
Todo con un interruptor y, donde haga falta, un deslizador. Que se escuche el cambio al instante.
- **Reducción de ruido** (la del sistema: `NoiseSuppressor`) y, si alcanza, una propia más fuerte. **[decidir]**
- **Control automático de ganancia** (sube lo bajo, baja lo fuerte).
- **Amplificación** con deslizador (en dB).
- **Ecualizador de 5 bandas** (por ejemplo 250 Hz, 500 Hz, 1 kHz, 2 kHz, 4 kHz y más).
- **Atajos:** «Voces» (realza 1 a 4 kHz, recorta graves), «Agudos +» (para pérdida en agudos, la más común), «Calle» (ruido fuerte), «Plano».
- **Balance izquierda/derecha**, por si un oído escucha mejor que el otro.
- **Limitador de seguridad:** siempre prendido, no se puede apagar. Tope de volumen configurable.
- Opcional, más adelante: **perfil auditivo** a partir del audiograma de Ber (cargar los dB por frecuencia y que arme el EQ solo). **[decidir]**

## 5. Subtítulos en vivo (el extra que más vale)
- Pantalla (o franja abajo) con lo que se dice, pasado a texto en vivo, **letra grande**.
- **Sin conexión** si el teléfono lo permite. Nada se manda afuera sin que Ber lo elija.
- Idioma de reconocimiento elegible (por defecto español).
- Se puede usar **con o sin** el audio: a veces solo leer alcanza.
- Botón para **agrandar/achicar** la letra y para **borrar** la pantalla.
- Ver ARQUITECTURA §5: compartir el micrófono con el reconocedor tiene trampa.

## 6. Arranque rápido (emergencia)
- **Mosaico en el panel rápido** («Orejón»): un toque y arranca con la última configuración.
- **Acceso directo** del ícono (mantener apretado): «Escuchar», «Subtítulos».
- **Widget** de un botón. **[decidir]**
- Opcional: arrancar solo al conectar un auricular determinado. **[decidir]**

## 7. Pantalla
- Pensada para usar **apurado y nervioso:** pocos botones, grandes, alto contraste.
- Pantalla principal: botón ESCUCHAR, medidor, «De dónde» y «Por dónde», volumen, atajo de EQ actual, botón Subtítulos.
- Ajustes: mejoras de sonido, tope de volumen, idioma, actualizador, Acerca de.
- Tema claro y oscuro. Diseño y marca: **[decidir]** (no hay maquetas todavía).

## 8. Privacidad y seguridad
- No se graba nada a disco por defecto. Sin internet obligatoria. Sin analíticas ni publicidad.
- **Limitador siempre activo**, volumen arranca en rampa, nunca un golpe al empezar.
- Aviso de volumen alto la primera vez que se pasa de cierto nivel (visual, no sonoro).

## 9. Que no lo maten (HyperOS y compañía)
- Servicio en primer plano tipo `microphone` con notificación permanente mientras escucha.
- Al primer uso, guiar para sacarla de la optimización de batería (y en Xiaomi, «Inicio automático» y «Sin restricciones»).
- Si Android lo mata igual, la notificación lo dice y un toque lo reanuda.

## 10. Lo de siempre del proyecto
- Betas por GitHub Releases con actualizador dentro de la app (aviso al abrir + «Buscar actualizaciones»).
- 13 idiomas (inglés por defecto, como las otras apps).
- Acerca de con la firma estándar (ver `REGLAS.md` del hub).
- Sin publicidad ni cartelitos.
