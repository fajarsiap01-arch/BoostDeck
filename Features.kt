package com.example.boostdeck

import android.content.Context

class Store(ctx: Context) {
    val sp = ctx.getSharedPreferences("bd", Context.MODE_PRIVATE)
    fun on(id: String) = sp.getBoolean("on_$id", false)
    fun setOn(id: String, v: Boolean) = sp.edit().putBoolean("on_$id", v).apply()
    var game: String
        get() = sp.getString("game", "com.dts.freefireth")!!
        set(v) = sp.edit().putString("game", v).apply()
}

/** Set setting + backup nilai lama biar bisa direstore */
private fun put(st: Store, ns: String, key: String, value: String) {
    val bk = "bk_${ns}_$key"
    if (!st.sp.contains(bk)) {
        val old = Shell.run("settings get $ns $key")
        st.sp.edit().putString(bk, old).apply()
    }
    Shell.run("settings put $ns $key $value")
}

private fun restore(st: Store, ns: String, key: String) {
    val bk = "bk_${ns}_$key"
    val old = st.sp.getString(bk, null) ?: return
    if (old == "null" || old.isBlank()) Shell.run("settings delete $ns $key")
    else Shell.run("settings put $ns $key $old")
    st.sp.edit().remove(bk).apply()
}

data class Feature(
    val id: String,
    val title: String,
    val desc: String,
    val oneShot: Boolean = false,           // tombol aksi, bukan toggle
    val enable: (Store) -> String,
    val disable: (Store) -> Unit = {}
)

val features = listOf(
    Feature("touch", "Touch Boost",
        "Mempercepat respon long-press, multi-tap, dan pointer speed.",
        enable = { st ->
            put(st, "secure", "long_press_timeout", "250")
            put(st, "secure", "multi_press_timeout", "250")
            put(st, "system", "pointer_speed", "5")
            "OK"
        },
        disable = { st ->
            restore(st, "secure", "long_press_timeout")
            restore(st, "secure", "multi_press_timeout")
            restore(st, "system", "pointer_speed")
        }),

    Feature("refresh", "Refresh Rate Lock",
        "Kunci refresh rate tinggi (120Hz) supaya frame stabil.",
        enable = { st ->
            put(st, "system", "min_refresh_rate", "120.0")
            put(st, "system", "peak_refresh_rate", "120.0")
            "OK"
        },
        disable = { st ->
            restore(st, "system", "min_refresh_rate")
            restore(st, "system", "peak_refresh_rate")
        }),

    Feature("dpi", "DPI Smart",
        "Turunkan DPI 10% biar tampilan HUD lebih lega. Bisa di-reset.",
        enable = { st ->
            val out = Shell.run("wm density")
            val phys = Regex("Physical density: (\\d+)").find(out)?.groupValues?.get(1)?.toIntOrNull()
            if (phys == null) "Gagal baca DPI" else {
                Shell.run("wm density ${(phys * 0.9).toInt()}"); "OK"
            }
        },
        disable = { Shell.run("wm density reset") }),

    Feature("gamemode", "Game Mode Performance",
        "Aktifkan Game Mode performance untuk game terpilih (Android 12+).",
        enable = { st -> Shell.run("cmd game mode performance ${st.game}").ifBlank { "OK" } },
        disable = { st -> Shell.run("cmd game mode standard ${st.game}") }),

    Feature("angle", "ANGLE Rendering (eksperimental)",
        "Render OpenGL ES via Vulkan (ANGLE). Hasil beda-beda tiap device.",
        enable = { st ->
            put(st, "global", "angle_gl_driver_selection_pkgs", st.game)
            put(st, "global", "angle_gl_driver_selection_values", "angle")
            "OK (restart game)"
        },
        disable = { st ->
            restore(st, "global", "angle_gl_driver_selection_pkgs")
            restore(st, "global", "angle_gl_driver_selection_values")
        }),

    Feature("anim", "Animasi Ringan",
        "Animation scale 0.5x supaya UI lebih responsif.",
        enable = { st ->
            listOf("window_animation_scale", "transition_animation_scale", "animator_duration_scale")
                .forEach { put(st, "global", it, "0.5") }
            "OK"
        },
        disable = { st ->
            listOf("window_animation_scale", "transition_animation_scale", "animator_duration_scale")
                .forEach { restore(st, "global", it) }
        }),

    Feature("compile", "Optimasi Game (Compile)",
        "Compile ulang game dengan speed-profile. Sekali jalan, bisa agak lama.",
        oneShot = true,
        enable = { st -> Shell.run("cmd package compile -m speed-profile -f ${st.game}").ifBlank { "Selesai" } }),

    Feature("cache", "Bersihkan Cache",
        "Trim cache semua aplikasi (cache game tidak dihapus manual).",
        oneShot = true,
        enable = { Shell.run("pm trim-caches 999G"); "Cache dibersihkan" }),

    Feature("kill", "Kill Background",
        "Matikan proses background supaya RAM lega sebelum main.",
        oneShot = true,
        enable = { Shell.run("am kill-all"); "Selesai" })
)