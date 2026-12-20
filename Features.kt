package com.example.boostdeck

import android.content.Context

class Store(ctx: Context) {
    val sp = ctx.getSharedPreferences("bd", Context.MODE_PRIVATE)

    fun on(id: String): Boolean = sp.getBoolean("on_$id", false)
    fun setOn(id: String, v: Boolean) {
        sp.edit().putBoolean("on_$id", v).apply()
    }

    var game: String
        get() = sp.getString("game", "com.dts.freefireth") ?: "com.dts.freefireth"
        set(v) {
            sp.edit().putString("game", v).apply()
        }
}

private fun putSetting(st: Store, ns: String, key: String, value: String) {
    val bk = "bk_${ns}_$key"
    if (!st.sp.contains(bk)) {
        val old = Shell.run("settings get $ns $key")
        st.sp.edit().putString(bk, old).apply()
    }
    Shell.run("settings put $ns $key $value")
}

private fun restoreSetting(st: Store, ns: String, key: String) {
    val bk = "bk_${ns}_$key"
    val old = st.sp.getString(bk, null) ?: return
    if (old == "null" || old.isBlank()) {
        Shell.run("settings delete $ns $key")
    } else {
        Shell.run("settings put $ns $key $old")
    }
    st.sp.edit().remove(bk).apply()
}

data class Feature(
    val id: String,
    val title: String,
    val desc: String,
    val oneShot: Boolean,
    val enable: (Store) -> String,
    val disable: (Store) -> Unit
)

private val animKeys = listOf(
    "window_animation_scale",
    "transition_animation_scale",
    "animator_duration_scale"
)

val features: List<Feature> = listOf(
    Feature(
        id = "touch",
        title = "Touch Boost",
        desc = "Mempercepat respon long-press, multi-tap, dan pointer speed.",
        oneShot = false,
        enable = { st ->
            putSetting(st, "secure", "long_press_timeout", "250")
            putSetting(st, "secure", "multi_press_timeout", "250")
            putSetting(st, "system", "pointer_speed", "5")
            "OK"
        },
        disable = { st ->
            restoreSetting(st, "secure", "long_press_timeout")
            restoreSetting(st, "secure", "multi_press_timeout")
            restoreSetting(st, "system", "pointer_speed")
        }
    ),
    Feature(
        id = "refresh",
        title = "Refresh Rate Lock",
        desc = "Kunci refresh rate tinggi (120Hz) supaya frame stabil.",
        oneShot = false,
        enable = { st ->
            putSetting(st, "system", "min_refresh_rate", "120.0")
            putSetting(st, "system", "peak_refresh_rate", "120.0")
            "OK"
        },
        disable = { st ->
            restoreSetting(st, "system", "min_refresh_rate")
            restoreSetting(st, "system", "peak_refresh_rate")
        }
    ),
    Feature(
        id = "dpi",
        title = "DPI Smart",
        desc = "Turunkan DPI 10% biar tampilan HUD lebih lega. Bisa di-reset.",
        oneShot = false,
        enable = { _ ->
            val out = Shell.run("wm density")
            val phys = Regex("Physical density: (\\d+)")
                .find(out)?.groupValues?.get(1)?.toIntOrNull()
            if (phys == null) {
                "Gagal baca DPI"
            } else {
                Shell.run("wm density ${(phys * 0.9).toInt()}")
                "OK"
            }
        },
        disable = { _ ->
            Shell.run("wm density reset")
            Unit
        }
    ),
    Feature(
        id = "gamemode",
        title = "Game Mode Performance",
        desc = "Aktifkan Game Mode performance untuk game terpilih (Android 12+).",
        oneShot = false,
        enable = { st ->
            val r = Shell.run("cmd game mode performance ${st.game}")
            if (r.isBlank()) "OK" else r
        },
        disable = { st ->
            Shell.run("cmd game mode standard ${st.game}")
            Unit
        }
    ),
    Feature(
        id = "angle",
        title = "ANGLE Rendering (eksperimental)",
        desc = "Render OpenGL ES via Vulkan (ANGLE). Hasil beda-beda tiap device.",
        oneShot = false,
        enable = { st ->
            putSetting(st, "global", "angle_gl_driver_selection_pkgs", st.game)
            putSetting(st, "global", "angle_gl_driver_selection_values", "angle")
            "OK (restart game)"
        },
        disable = { st ->
            restoreSetting(st, "global", "angle_gl_driver_selection_pkgs")
            restoreSetting(st, "global", "angle_gl_driver_selection_values")
        }
    ),
    Feature(
        id = "anim",
        title = "Animasi Ringan",
        desc = "Animation scale 0.5x supaya UI lebih responsif.",
        oneShot = false,
        enable = { st ->
            animKeys.forEach { putSetting(st, "global", it, "0.5") }
            "OK"
        },
        disable = { st ->
            animKeys.forEach { restoreSetting(st, "global", it) }
        }
    ),
    Feature(
        id = "compile",
        title = "Optimasi Game (Compile)",
        desc = "Compile ulang game dengan speed-profile. Sekali jalan, bisa agak lama.",
        oneShot = true,
        enable = { st ->
            val r = Shell.run("cmd package compile -m speed-profile -f ${st.game}")
            if (r.isBlank()) "Selesai" else r
        },
        disable = { _ -> }
    ),
    Feature(
        id = "cache",
        title = "Bersihkan Cache",
        desc = "Trim cache semua aplikasi.",
        oneShot = true,
        enable = { _ ->
            Shell.run("pm trim-caches 999G")
            "Cache dibersihkan"
        },
        disable = { _ -> }
    ),
    Feature(
        id = "kill",
        title = "Kill Background",
        desc = "Matikan proses background supaya RAM lega sebelum main.",
        oneShot = true,
        enable = { _ ->
            Shell.run("am kill-all")
            "Selesai"
        },
        disable = { _ -> }
    )
)