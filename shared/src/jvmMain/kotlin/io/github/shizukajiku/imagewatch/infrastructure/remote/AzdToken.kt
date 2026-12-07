package io.github.shizukajiku.imagewatch.infrastructure.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.concurrent.TimeUnit

// La doble barra es intencional: la audiencia de Power Automate termina en `/`.
private const val FLOW_SCOPE = "https://service.flow.microsoft.com//.default"
private const val LOGIN_HINT = "No se pudo obtener el token. Instala azd y ejecuta «azd auth login»."

/** Token delegado del usuario que ya inició sesión en `azd`; azd lo cachea y lo renueva solo. */
suspend fun azdFlowToken(): String = withContext(Dispatchers.IO) {
    val process = runCatching {
        ProcessBuilder("azd", "auth", "token", "--scope", FLOW_SCOPE, "--output", "json", "--no-prompt")
            .redirectError(ProcessBuilder.Redirect.DISCARD)
            .start()
    }.getOrElse { error(LOGIN_HINT) }
    process.outputStream.close()
    // La salida es un JSON de pocos KB: cabe en el búfer de la tubería, se puede leer al terminar.
    if (!process.waitFor(30, TimeUnit.SECONDS)) {
        process.destroyForcibly()
        error(LOGIN_HINT)
    }
    check(process.exitValue() == 0) { LOGIN_HINT }
    val output = process.inputStream.bufferedReader().readText()
    Json.parseToJsonElement(output).jsonObject.getValue("token").jsonPrimitive.content
}
