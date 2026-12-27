package com.josue.navajasuiza

data class Salud(
    val internetOk: Boolean?,
    val rxDbm: Double?,
    val txDbm: Double?,
    val uptime: String?,
    val sesionPppoe: String?,
    val errores: String?,
    val modelo: String?,
    // Fase 2 (0.2.0): lectura completa del tablero
    val firmware: String? = null,
    val wanEstado: String? = null,
    val wanTipo: String? = null,
    val wanIp: String? = null,
    val wanGateway: String? = null,
    val wanDns: String? = null,
    val wifiOk: Boolean? = null,
    val voipOk: Boolean? = null,
    val totalDispositivosPanel: Int? = null,
    val ssid24: String? = null,
    val ssid5: String? = null,
    val temperaturaOptica: String? = null,
    // 0.3.1: fibra por etiquetas exactas de wan_status.cgi?gpon
    val umbralInferiorDbm: Double? = null,
    val umbralSuperiorDbm: Double? = null,
    val corrienteLaserUa: String? = null,
    val voltajeOpticoUv: String? = null,
    // 0.3.4: campos exactos de gpon_status (evidencia de consola)
    val estadoOptico: String? = null,
    val erroresOpticos: String? = null,
    // 0.4.0 sección 2: conteos solo si el parseo es seguro; null =
    // «en construcción» con motivo, nunca 0 falso.
    val conteo24: Int? = null,
    val conteo5: Int? = null,
    val conteoCable: Int? = null,
    // 0.5.0 sección 3: activos cuya InterfaceType no clasifica en
    // banda conocida; se cuentan aparte, nunca se inventa su banda.
    val conteoSinBanda: Int? = null,
    val dispositivosMotivo: String? = null
) {
    /** Semáforo según los umbrales que reporta el propio módem. */
    fun semaforo(): String {
        val rx = rxDbm ?: return "⚪ Sin dato de fibra"
        val inf = umbralInferiorDbm; val sup = umbralSuperiorDbm
        if (inf != null && sup != null) {
            val fuera = when { rx < inf -> inf - rx; rx > sup -> rx - sup; else -> 0.0 }
            return when {
                fuera == 0.0 -> "🟢 Fibra sana"
                fuera <= 2.0 -> "🟡 Fibra justa, vigilar"
                rx < inf -> "🔴 Fibra débil, reportar a Telmex"
                else -> "🔴 Señal fuera de umbral, reportar a Telmex"
            }
        }
        return when {
            rx >= -25.0 -> "🟢 Fibra sana"
            rx >= -28.0 -> "🟡 Fibra justa, vigilar"
            else -> "🔴 Fibra débil, reportar a Telmex"
        }
    }
}

data class Dispositivo(
    val nombre: String,
    val tipo: String,
    val banda: String,
    val ip: String?,
    val activo: Boolean,
    val interfaz: String? = null,
    val ssid: String? = null
)

data class Lectura(
    val salud: Salud,
    val dispositivos: List<Dispositivo>,
    val diagnostico: List<String>,
    val fechaEpochMs: Long = System.currentTimeMillis(),
    val desdeCache: Boolean = false
)

sealed class Resultado {
    data class Ok(val lectura: Lectura) : Resultado()
    data class Error(val mensaje: String, val diagnostico: List<String>) : Resultado()
}

interface ModemAdapter {
    fun leer(host: String, usuario: String, contrasena: String): Resultado
}

fun inferirTipo(nombre: String): String {
    val n = nombre.lowercase()
    return when {
        listOf("tv", "television", "roku", "chromecast", "fire").any { n.contains(it) } -> "Televisión"
        listOf("ipc", "cam", "camera", "icsee").any { n.contains(it) } -> "Cámara IP"
        listOf("deco", "mesh", "extensor", "repeater", "wlan0").any { n.contains(it) } -> "Equipo de red"
        listOf("redmi", "galaxy", "poco", "realme", "zte", "iphone", "moto", "vivo", "honor", "blade").any { n.contains(it) } -> "Teléfono"
        listOf("pc", "laptop", "desktop", "macbook", "imac").any { n.contains(it) } -> "Computadora"
        n.startsWith("unknown") -> "Desconocido"
        else -> "Dispositivo"
    }
}

sealed class ResultadoReinicio {
    data class Ok(val mensaje: String, val diagnostico: List<String>) : ResultadoReinicio()
    data class Error(val mensaje: String, val diagnostico: List<String>) : ResultadoReinicio()
}
