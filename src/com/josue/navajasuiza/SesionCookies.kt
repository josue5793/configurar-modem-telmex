package com.josue.navajasuiza

/**
 * Jar de cookies de sesión tal cual las pone el panel (0.5.3).
 *
 * Evidencia de Josué en 0.5.2: el POST /reboot.cgi?reboot devolvió
 * «Bad request for invalid parameter in the coookie.» El manejo
 * anterior usaba CookieManager/HttpCookie.parse(...).first():
 * re-interpreta el valor (comillas, codificación), descarta las
 * demás cookies si una cabecera Set-Cookie trae varias combinadas
 * y el almacén puede conservar el mismo nombre dos veces (sid de
 * una sesión anterior junto al nuevo), que es justo un parámetro
 * de cookie inválido para el firmware.
 *
 * Este jar conserva cada par nombre=valor EXACTO como llegó
 * (sin re-codificar ni quitar comillas), en orden de llegada,
 * una sola entrada por nombre (la más reciente reemplaza a la
 * anterior) y borra las que el panel expira (valor vacío,
 * Max-Age<=0 o Expires en el pasado). Nunca se registran valores:
 * el diagnóstico solo lleva nombres y longitudes.
 */
class SesionCookies {

    private val jar = LinkedHashMap<String, String>()

    fun limpiar() = jar.clear()

    /** Cabecera Cookie lista para enviar, o null si no hay ninguna. */
    fun cabecera(): String? =
        if (jar.isEmpty()) null
        else jar.entries.joinToString("; ") { "${it.key}=${it.value}" }

    /** Nombres y longitudes para el diagnóstico; nunca valores. */
    fun resumen(): String =
        if (jar.isEmpty()) "(ninguna)"
        else jar.entries.joinToString(", ") { "${it.key}(${it.value.length})" }

    fun nombres(): List<String> = jar.keys.toList()

    /**
     * Absorbe las cabeceras Set-Cookie de una respuesta. Devuelve
     * el resumen (nombres/longitudes) de lo recibido, para el
     * diagnóstico. Una cabecera puede traer varias cookies
     * combinadas separadas por coma; se separan sin romper el
     * Expires (que también lleva coma: «Wed, 21 Oct ...»).
     */
    fun absorber(setCookies: List<String>?): String {
        if (setCookies.isNullOrEmpty()) return "(ninguna)"
        val recibidas = mutableListOf<Pair<String, Int>>()
        for (cabeceraCruda in setCookies) {
            for (cookieCruda in separarCombinadas(cabeceraCruda)) {
                val partes = cookieCruda.split(";")
                val par = partes.firstOrNull()?.trim().orEmpty()
                val eq = par.indexOf('=')
                if (eq <= 0) continue
                val nombre = par.substring(0, eq).trim()
                // Valor exacto, sin re-codificar ni quitar comillas.
                val valor = par.substring(eq + 1).trim()
                if (nombre.isEmpty() ||
                    nombre.any { it.isWhitespace() || it == ';' || it == ',' }) continue
                val atributos = partes.drop(1).map { it.trim() }
                if (valor.isEmpty() || expirada(atributos)) {
                    jar.remove(nombre)
                } else {
                    // Una sola entrada por nombre: la nueva reemplaza
                    // a la de la sesión anterior, sin duplicar sid.
                    jar[nombre] = valor
                }
                recibidas.add(nombre to valor.length)
            }
        }
        return if (recibidas.isEmpty()) "(ninguna reconocida)"
        else recibidas.joinToString(", ") { "${it.first}(${it.second})" }
    }

    private fun expirada(atributos: List<String>): Boolean {
        for (a in atributos) {
            val eq = a.indexOf('=')
            if (eq <= 0) continue
            val nombre = a.substring(0, eq).trim().lowercase()
            val valor = a.substring(eq + 1).trim()
            if (nombre == "max-age" && (valor.toLongOrNull() ?: 1L) <= 0L) return true
            if (nombre == "expires" && esFechaPasada(valor)) return true
        }
        return false
    }

    private fun esFechaPasada(valor: String): Boolean {
        // Formatos típicos del firmware: RFC 1123 y variantes con
        // guiones. Si no se puede parsear, no se borra nada.
        val formatos = listOf(
            "EEE, dd MMM yyyy HH:mm:ss zzz",
            "EEE, dd-MMM-yyyy HH:mm:ss zzz",
            "EEE, dd MMM yy HH:mm:ss zzz")
        for (f in formatos) {
            val fecha = runCatching {
                java.text.SimpleDateFormat(f, java.util.Locale.US)
                    .apply { isLenient = false }.parse(valor)
            }.getOrNull()
            if (fecha != null) return fecha.time < System.currentTimeMillis()
        }
        return false
    }

    companion object {
        private val atributos = setOf(
            "path", "domain", "expires", "max-age", "secure",
            "httponly", "samesite", "version", "comment", "priority")

        /**
         * Separa «a=1; Path=/, b=2; Path=/» en dos cookies. La coma
         * del Expires no separa porque tras ella viene el día
         * («21 Oct»), no un nombre=valor nuevo; y un atributo
         * conocido tras la coma tampoco abre cookie nueva.
         */
        fun separarCombinadas(cabecera: String): List<String> {
            val salida = mutableListOf<String>()
            var inicio = 0
            var i = 0
            while (i < cabecera.length) {
                if (cabecera[i] == ',') {
                    val resto = cabecera.substring(i + 1).trimStart()
                    val eq = resto.indexOf('=')
                    val puntoYComa = resto.indexOf(';')
                    if (eq > 0 && (puntoYComa < 0 || eq < puntoYComa)) {
                        val nombre = resto.substring(0, eq).trim()
                        if (nombre.isNotEmpty() &&
                            nombre.none { it.isWhitespace() } &&
                            nombre.lowercase() !in atributos) {
                            salida.add(cabecera.substring(inicio, i).trim())
                            inicio = cabecera.length - resto.length
                            i = inicio
                            continue
                        }
                    }
                }
                i++
            }
            salida.add(cabecera.substring(inicio).trim())
            return salida.filter { it.isNotEmpty() }
        }
    }
}
