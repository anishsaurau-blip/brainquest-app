package com.kwire.brainquest

import android.content.Context

/** Small saved settings: the code typed in the app. */
object Store {
    private const val FILE = "brainquest"
    fun code(ctx: Context): String? =
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString("code", null)?.takeIf { it.isNotBlank() }

    fun setCode(ctx: Context, code: String?) {
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString("code", code ?: "").apply()
    }
}
