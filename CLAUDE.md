# Instrucciones para Claude

Este repo es parte del proyecto **Android recauchutado** de Bernardo Soage (@Sr.BernS · Corrientes, Argentina),
junto con GestuBernS, Q'App (QarentenApp), JustAnotherPlayer, FlareBelt y Orejón.

## Antes de hacer cualquier cosa
1. Leé el repo **`bersoage/android-recauchutado`** (privado), empezando por `LEER-PRIMERO.md`, y seguí `REGLAS.md`.
   Si no está conectado a la sesión, pedile al usuario que lo agregue. La ficha de esta app es `apps/orejon.md`.
2. Regla principal: **no hacer nada hasta que el usuario confirme la orden.** Primero se propone, después se hace.

## Al terminar algo
Anotalo en `BITACORA.md` de `bersoage/android-recauchutado` y actualizá la ficha de esta app (`apps/orejon.md`) y `pendientes.md`.

---

# Orejón: instrucciones específicas

## Qué es
Ber es sordo y usa audífonos. A veces se los olvida. Orejón convierte el teléfono en un **audífono de emergencia**:
escucha el micrófono (del teléfono o de un auricular Bluetooth) y lo pasa **en vivo** a los auriculares, con mejoras
de sonido y, como extra, **subtítulos en vivo**.

**No es un juguete:** lo va a usar en la calle, en una consulta médica o en una emergencia. Prioridades, en orden:
1. **Que arranque rápido y no se corte.**
2. **Poca latencia** (con atraso no puede leer los labios).
3. **Que no le haga daño al oído:** tope de volumen y limitador siempre prendidos.
4. Recién después, chiches.

## Leer antes de tocar nada, en este orden
1. [`docs/REQUISITOS.md`](docs/REQUISITOS.md): qué tiene que hacer. **Es la fuente de verdad.**
2. [`docs/ARQUITECTURA.md`](docs/ARQUITECTURA.md): stack y diseño técnico **propuestos** (se confirman con Ber).
3. [`docs/PENDIENTES.md`](docs/PENDIENTES.md): decisiones abiertas. **Preguntar antes de implementar lo afectado.**

## Cómo trabajar con Ber (el dueño)
- Escribile en **español rioplatense**, informal, corto, irreverente; le gustan las puteadas ("boludo").
- **No programes ni cambies diseño hasta que diga "hacelo".** Aprobar una idea ("genial", "me gusta") no es orden de programar.
- Propuestas numeradas con la opción recomendada marcada, así contesta "1 sí 2 no".
- **Mínimo riesgo:** cambios chicos, uno por vez, que compilen.
- Cada beta lleva su número (**beta N**) en `versionName` y en el nombre del APK.
- Las betas se entregan como **GitHub Releases** de `bersoage/Orejon` y a Ber se le pasa el **link de descarga** en un bloque de código.
- Firma en Acerca de, como en las otras apps: «Orejón», versión, «Creada por Bernardo Soage», «Corrientes, Argentina · 2026», con el ícono grande a la derecha.
- Todas las versiones firmadas con **la misma clave**. El keystore y las contraseñas nunca van al repo.
- **Ber es sordo:** nada de avisos solo sonoros. Todo aviso tiene que ser visual (y vibración si suma).

## Reglas técnicas que no se negocian
- **Limitador de salida siempre activo** y tope de volumen configurable. Nunca un pico al arrancar (subir el volumen en rampa).
- **Nada sale del teléfono:** ni audio ni texto de los subtítulos. Sin internet obligatoria, sin analíticas, sin publicidad.
- **No grabar** a disco salvo que Ber lo pida explícitamente (y entonces con aviso visible).
- Servicio en primer plano de tipo `microphone` mientras escucha, con notificación para cortar.
- Todo texto en `strings.xml`, en los 13 idiomas de las otras apps (inglés por defecto). Ver el hub.
