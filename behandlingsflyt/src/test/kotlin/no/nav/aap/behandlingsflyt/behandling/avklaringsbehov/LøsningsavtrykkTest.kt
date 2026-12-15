package no.nav.aap.behandlingsflyt.behandling.avklaringsbehov

import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løsning.SykdomsvurderingForBrevLøsning
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løsning.AvklarSykdomLøsning
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.ArbeidsevneNedsattValg
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.flate.SykdomsvurderingLøsningDto
import no.nav.aap.verdityper.dokument.JournalpostId
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate

class LøsningsavtrykkTest {

    @Test
    fun `lik løsning gir likt avtrykk`() {
        assertThat(Løsningsavtrykk.av(SykdomsvurderingForBrevLøsning(vurdering = "En vurdering")))
            .isEqualTo(Løsningsavtrykk.av(SykdomsvurderingForBrevLøsning(vurdering = "En vurdering")))
    }

    @Test
    fun `endret innhold gir nytt avtrykk`() {
        assertThat(Løsningsavtrykk.av(SykdomsvurderingForBrevLøsning(vurdering = "En vurdering")))
            .isNotEqualTo(Løsningsavtrykk.av(SykdomsvurderingForBrevLøsning(vurdering = "En annen vurdering")))
    }

    @Test
    fun `rekkefølge på dokumenter har ikke betydning`() {
        val dokumenter = listOf(JournalpostId("1"), JournalpostId("2"))
        assertThat(Løsningsavtrykk.av(sykdom(dokumenter)))
            .isEqualTo(Løsningsavtrykk.av(sykdom(dokumenter.reversed())))
    }

    private fun sykdom(dokumenter: List<JournalpostId>) = AvklarSykdomLøsning(
        løsningerForPerioder = listOf(
            SykdomsvurderingLøsningDto(
                begrunnelse = "Begrunnelse",
                dokumenterBruktIVurdering = dokumenter,
                harSkadeSykdomEllerLyte = true,
                erSkadeSykdomEllerLyteVesentligdel = true,
                erNedsettelseIArbeidsevneMerEnnHalvparten = true,
                erNedsettelseIArbeidsevneMerEnnYrkesskadeGrense = null,
                harNedsattArbeidsevne = ArbeidsevneNedsattValg.JA,
                yrkesskadeBegrunnelse = null,
                fom = LocalDate.of(2024, 1, 1),
                tom = null
            )
        )
    )
}
