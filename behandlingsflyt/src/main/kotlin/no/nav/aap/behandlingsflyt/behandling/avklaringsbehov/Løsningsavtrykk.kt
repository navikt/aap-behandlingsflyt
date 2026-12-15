package no.nav.aap.behandlingsflyt.behandling.avklaringsbehov

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.ArrayNode
import com.fasterxml.jackson.databind.node.ObjectNode
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løsning.AvklaringsbehovLøsning
import no.nav.aap.komponenter.json.DefaultJsonMapper
import java.security.MessageDigest

/**
 * Stabilt avtrykk av innholdet i en løsning, brukt til å se om saksbehandler har endret vurderingen sin.
 * Rekkefølge på felt og elementer i lister har ikke betydning, og metadata som ikke er en del av vurderingen
 * (type og hvem/når) er utelatt.
 */
object Løsningsavtrykk {
    internal val metadatafelt =
        setOf("behovstype", "vurdertAv", "vurdertTidspunkt", "opprettet", "opprettetTid", "opprettetTidspunkt")

    fun av(løsning: AvklaringsbehovLøsning): String {
        val json = DefaultJsonMapper.objectMapper().valueToTree<JsonNode>(løsning)
        val kanonisk = kanoniser(json)
        val digest = MessageDigest.getInstance("SHA-256").digest(kanonisk.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun kanoniser(node: JsonNode): String {
        return when (node) {
            is ObjectNode -> node.properties()
                .filter { (navn, _) -> navn !in metadatafelt }
                .sortedBy { (navn, _) -> navn }
                .joinToString(prefix = "{", postfix = "}", separator = ",") { (navn, verdi) ->
                    "\"$navn\":${kanoniser(verdi)}"
                }

            is ArrayNode -> node.map { kanoniser(it) }
                .sorted()
                .joinToString(prefix = "[", postfix = "]", separator = ",")

            else -> node.toString()
        }
    }
}
