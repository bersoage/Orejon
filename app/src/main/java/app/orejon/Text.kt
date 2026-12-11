package app.orejon

import android.content.Context
import androidx.annotation.StringRes

/** Contexto de la app, para sacar textos fuera de las pantallas. */
object App { lateinit var ctx: Context }

/** Texto traducido (sigue el idioma de la app). Sirve en composables y fuera de ellos. */
fun t(@StringRes id: Int, vararg args: Any?): String = App.ctx.getString(id, *args)
