package no.nav.aap.behandlingsflyt.behandling.avklaringsbehov

import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.inMemoryRepositoryProvider
import kotlin.test.Test
import kotlin.test.assertEquals

class SamordningOgBeregningSjekkerTest {
    @Test
    fun `dekker alle totrinnsbehov for samordning og beregning`() {
        val definisjoner = samordningOgBeregningSjekker(inMemoryRepositoryProvider).keys

        assertEquals(
            setOf(
                Definisjon.AVKLAR_SAMORDNING_SYKESTIPEND,
                Definisjon.AVKLAR_SAMORDNING_GRADERING,
                Definisjon.AVKLAR_SAMORDNING_UFØRE,
                Definisjon.SAMORDNING_ANDRE_STATLIGE_YTELSER,
                Definisjon.SAMORDNING_ARBEIDSGIVER,
                Definisjon.SAMORDNING_BARNEPENSJON,
                Definisjon.SAMORDNING_REFUSJONS_KRAV,
                Definisjon.FASTSETT_BEREGNINGSTIDSPUNKT,
                Definisjon.FASTSETT_YRKESSKADEINNTEKT,
                Definisjon.FASTSETT_MANUELL_INNTEKT
            ),
            definisjoner
        )
    }
}
