package com.josue.navajasuiza

import java.net.URLEncoder
import java.security.KeyFactory
import java.security.SecureRandom
import java.security.interfaces.RSAPublicKey
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Login cifrado exacto del Nokia G-1425G-A según el diagnóstico de Josué
 * (26-dic-2026): el submit() de la página arma
 *   &username=U&password=encodeURIComponent(P)&csrf_token=T&nonce=N
 *   &enckey=escape(dec_key)&enciv=escape(dec_iv)
 * y lo manda como crypto_page.encrypt_post_data(pubkey, postdata) a
 * POST /login.cgi. Éxito: HTTP 299 + header X-SID; dec_key/dec_iv quedan
 * asociados al sid para descifrar respuestas (aes_decrypt).
 *
 * Nota: crypto_page.js también trae login_page.submit (userhash/response
 * SHA-256), pero la página de este firmware usa username/password
 * cifrados como arriba; se implementa el de la página.
 */
object CryptoLogin {

    data class DatosLogin(val nonce: String, val token: String, val pubkeyPem: String)
    data class Peticion(val cuerpo: String, val decKeyB64: String, val decIvB64: String)

    private val aleatorio = SecureRandom()

    /** base64url_escape de crypto_page: +->-, /->_, =->. */
    fun base64urlEscape(b64: String): String = b64
        .replace('+', '-').replace('/', '_').replace('=', '.')

    /** base64url estilo SJCL para ct: alfabeto -_ y sin padding. */
    fun base64urlSinPadding(datos: ByteArray): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(datos)

    fun base64(datos: ByteArray): String = Base64.getEncoder().encodeToString(datos)

    /** encodeURIComponent de JavaScript. */
    fun encodeURIComponent(s: String): String {
        val sb = StringBuilder()
        for (b in s.toByteArray(Charsets.UTF_8)) {
            val c = b.toInt().toChar()
            if (c.isLetterOrDigit() || c in "-_.!~*'()") sb.append(c)
            else sb.append("%%%02X".format(b.toInt() and 0xFF))
        }
        return sb.toString()
    }

    /** Extrae nonce, token y pubkey en vivo de la página/scripts del login. */
    fun extraerDatos(textos: List<String>): DatosLogin? {
        val todo = textos.joinToString("\n")
        fun variable(nombre: String): String? =
            Regex("""(?i)\b$nombre\s*=\s*["']([^"']*)["']""").find(todo)?.groupValues?.get(1)
        val nonce = variable("nonce") ?: return null
        val token = variable("token") ?: variable("csrf_token") ?: return null
        val pubkey = Parser.extraerPubkey(textos) ?: return null
        val pem = normalizarPem(pubkey) ?: return null
        return DatosLogin(nonce, token, pem)
    }

    /** Normaliza PEM con \n literales o concatenaciones a PEM estándar. */
    fun normalizarPem(crudo: String): String? {
        val limpio = crudo.replace("\\n", "\n").replace("\\r", "")
        val m = Regex("(?is)-----BEGIN PUBLIC KEY-----(.*?)-----END PUBLIC KEY-----")
            .find(limpio) ?: return null
        val b64 = m.groupValues[1].replace(Regex("[^A-Za-z0-9+/=]"), "")
        if (b64.isBlank()) return null
        val lineas = b64.chunked(64).joinToString("\n")
        return "-----BEGIN PUBLIC KEY-----\n$lineas\n-----END PUBLIC KEY-----"
    }

    fun clavePublica(pem: String): RSAPublicKey {
        val b64 = pem.lines().filter { !it.contains("-----") }.joinToString("")
        val bytes = Base64.getDecoder().decode(b64)
        return KeyFactory.getInstance("RSA")
            .generatePublic(X509EncodedKeySpec(bytes)) as RSAPublicKey
    }

    fun aesCifrar(clave: ByteArray, iv: ByteArray, texto: String): ByteArray {
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(clave, "AES"), IvParameterSpec(iv))
        return cipher.doFinal(texto.toByteArray(Charsets.UTF_8))
    }

    fun aesDescifrar(clave: ByteArray, iv: ByteArray, datos: ByteArray): String {
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(clave, "AES"), IvParameterSpec(iv))
        return String(cipher.doFinal(datos), Charsets.UTF_8)
    }

    /** encrypt_post_data(pubkey, plaintext) de crypto_page.js. */
    fun encryptPostData(pubkeyPem: String, plaintext: String,
                        aeskey: ByteArray = ByteArray(16).also { aleatorio.nextBytes(it) },
                        iv: ByteArray = ByteArray(16).also { aleatorio.nextBytes(it) }): String {
        val ct = base64urlSinPadding(aesCifrar(aeskey, iv, plaintext))
        val aesinfo = base64(aeskey) + " " + base64(iv)
        val rsa = Cipher.getInstance("RSA/ECB/PKCS1Padding")
        rsa.init(Cipher.ENCRYPT_MODE, clavePublica(pubkeyPem))
        val ck = base64urlEscape(base64(rsa.doFinal(aesinfo.toByteArray(Charsets.UTF_8))))
        return "encrypted=1&ct=$ct&ck=$ck"
    }

    /** Cuerpo completo del POST /login.cgi, un solo intento por toque. */
    fun construirPeticion(datos: DatosLogin, usuario: String, contrasena: String): Peticion {
        val decKey = ByteArray(16).also { aleatorio.nextBytes(it) }
        val decIv = ByteArray(16).also { aleatorio.nextBytes(it) }
        val decKeyB64 = base64(decKey)
        val decIvB64 = base64(decIv)
        val postdata = "&username=" + usuario +
            "&password=" + encodeURIComponent(contrasena) +
            "&csrf_token=" + datos.token +
            "&nonce=" + datos.nonce +
            "&enckey=" + base64urlEscape(decKeyB64) +
            "&enciv=" + base64urlEscape(decIvB64)
        return Peticion(encryptPostData(datos.pubkeyPem, postdata), decKeyB64, decIvB64)
    }

    /**
     * aes_decrypt de crypto_page: si la respuesta viene cifrada en base64
     * estándar, la descifra con dec_key/dec_iv; si no, devuelve el texto.
     */
    fun descifrarRespuesta(texto: String, decKeyB64: String?, decIvB64: String?): String {
        if (decKeyB64 == null || decIvB64 == null) return texto
        val limpio = texto.trim()
        if (limpio.contains('<') || limpio.length < 24) return texto
        return runCatching {
            val claro = aesDescifrar(
                Base64.getDecoder().decode(decKeyB64),
                Base64.getDecoder().decode(decIvB64),
                Base64.getDecoder().decode(limpio))
            if (claro.contains('<') || claro.trimStart().startsWith("{"))
                claro else texto
        }.getOrElse { texto }
    }

    /** Codifica el cuerpo tal cual lo manda $.ajax (ya viene en formato form). */
    fun cuerpoForm(cuerpo: String): ByteArray = cuerpo.toByteArray(Charsets.UTF_8)

    @Suppress("unused")
    private fun urlEncode(s: String): String = URLEncoder.encode(s, "UTF-8")
}
