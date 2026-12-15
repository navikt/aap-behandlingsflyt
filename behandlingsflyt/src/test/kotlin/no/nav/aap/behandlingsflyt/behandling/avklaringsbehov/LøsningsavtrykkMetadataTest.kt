package no.nav.aap.behandlingsflyt.behandling.avklaringsbehov

import com.fasterxml.jackson.databind.JavaType
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løsning.utledSubtypesTilAvklaringsbehovLøsning
import no.nav.aap.komponenter.json.DefaultJsonMapper
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZonedDateTime

class LøsningsavtrykkMetadataTest {

    private val tidspunktTyper = setOf<Class<*>>(
        LocalDateTime::class.java,
        Instant::class.java,
        OffsetDateTime::class.java,
        ZonedDateTime::class.java
    )

    /**
     * Et tidspunkt i en løsning er nesten alltid metadata (når noe ble opprettet eller vurdert), ikke en del av
     * selve vurderingen. Slike felt gir falsk «endret» i avtrykket med mindre de står i [Løsningsavtrykk.metadatafelt].
     * Er tidspunktet en del av vurderingen, legg det inn i [tillatteTidspunkt] med begrunnelse.
     */
    @Test
    fun `tidspunktfelt i løsninger er utelatt fra avtrykket`() {
        val mapper = DefaultJsonMapper.objectMapper()
        val funn = sortedSetOf<String>()
        utledSubtypesTilAvklaringsbehovLøsning().forEach {
            finnTidspunkt(it.simpleName, mapper.constructType(it), funn, mutableSetOf())
        }

        assertThat(funn - tillatteTidspunkt).isEmpty()
    }

    private val tillatteTidspunkt = emptySet<String>()

    private fun finnTidspunkt(sti: String, type: JavaType, funn: MutableSet<String>, besøkt: MutableSet<Class<*>>) {
        val klasse = type.rawClass
        when {
            type.isContainerType -> type.contentType?.let { finnTidspunkt("$sti[]", it, funn, besøkt) }
            klasse.isPrimitive || klasse.isEnum || klasse.name.startsWith("java.") || !besøkt.add(klasse) -> return
            else -> DefaultJsonMapper.objectMapper().serializationConfig.introspect(type).findProperties()
                .filter { it.name !in Løsningsavtrykk.metadatafelt }
                .forEach { egenskap ->
                    val navn = "$sti.${egenskap.name}"
                    if (egenskap.primaryType.rawClass in tidspunktTyper) funn.add(navn)
                    finnTidspunkt(navn, egenskap.primaryType, funn, besøkt)
                }
        }
    }
}
