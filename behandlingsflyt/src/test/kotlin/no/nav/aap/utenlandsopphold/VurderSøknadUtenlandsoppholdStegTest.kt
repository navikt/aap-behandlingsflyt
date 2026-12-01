package no.nav.aap.utenlandsopphold

import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.Avklaringsbehov
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.AvklaringsbehovService
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.Avklaringsbehovene
import no.nav.aap.behandlingsflyt.help.flytKontekstMedPerioder
import no.nav.aap.behandlingsflyt.help.opprettInMemorySakOgRevurdering
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.Behandling
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryAvklaringsbehovRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemorySøknadOmUtenlandsoppholdRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.inMemoryRepositoryProvider
import no.nav.aap.behandlingsflyt.test.minimalGatewayProvider
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Bruker
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime

class VurderSøknadUtenlandsoppholdStegTest {
    private val repository = InMemorySøknadOmUtenlandsoppholdRepository
    private val steg = VurderSøknadUtenlandsoppholdSteg(
        AvklaringsbehovService(inMemoryRepositoryProvider, minimalGatewayProvider()),
        repository,
    )

    @Test
    fun `kopiert grunnlag fra forrige behandling gir åpent avklaringsbehov, også når steget kjøres flere ganger`() {
        val (_, forrige, behandling) = opprettInMemorySakOgRevurdering()
        repository.lagre(forrige.id, vurdertI(forrige.id, "SWE"))
        repository.kopier(forrige.id, behandling.id)
        val kontekst = flytKontekstMedPerioder { this.behandling = behandling }

        steg.utfør(kontekst)
        steg.utfør(kontekst)

        assertThat(hentBehov(behandling)!!.erÅpent()).isTrue
    }

    @Test
    fun `vurdering i denne behandlingen lukker avklaringsbehovet`() {
        val (_, forrige, behandling) = opprettInMemorySakOgRevurdering()
        val kontekst = flytKontekstMedPerioder { this.behandling = behandling }
        steg.utfør(kontekst)

        repository.lagre(behandling.id, vurdertI(forrige.id, "SWE").medBegrunnelseI(behandling.id))
        løsBehov(behandling)
        steg.utfør(kontekst)

        assertThat(hentBehov(behandling)!!.erÅpent()).isFalse
    }

    @Test
    fun `løst behov uten vurdering i grunnlaget forblir lukket, slik at ingen endring kan fullføres`() {
        val (_, forrige, behandling) = opprettInMemorySakOgRevurdering()
        repository.lagre(forrige.id, vurdertI(forrige.id, "SWE"))
        repository.kopier(forrige.id, behandling.id)
        val kontekst = flytKontekstMedPerioder { this.behandling = behandling }
        steg.utfør(kontekst)
        løsBehov(behandling)

        steg.utfør(kontekst)

        assertThat(hentBehov(behandling)!!.erÅpent()).isFalse
    }

    private fun vurdertI(behandlingId: BehandlingId, land: String) = SøknadOmUtenlandsoppholdGrunnlag(
        godkjente = listOf(
            Opphold(
                land, Periode(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 10)),
                Bruker("Z1"), LocalDateTime.now(), behandlingId
            )
        ),
        underkjente = emptyList(),
        begrunnelser = listOf(begrunnelse("b", "Z1", behandlingId)),
    )

    private fun SøknadOmUtenlandsoppholdGrunnlag.medBegrunnelseI(behandlingId: BehandlingId) = copy(
        begrunnelser = begrunnelser + begrunnelse("ny", "Z2", behandlingId)
    )

    private fun begrunnelse(tekst: String, saksbehandler: String, behandlingId: BehandlingId) =
        SøknadOmUtenlandsoppholdBegrunnelse(
            SøknadOmUtenlandsoppholdUtfall.GODKJENT,
            tekst,
            Bruker(saksbehandler),
            LocalDateTime.now(),
            behandlingId,
        )

    private fun løsBehov(behandling: Behandling) {
        Avklaringsbehovene(InMemoryAvklaringsbehovRepository, behandling.id).løsAvklaringsbehov(
            Definisjon.VURDER_SØKNAD_UTENLANDSOPPHOLD,
            begrunnelse = "...",
            endretAv = Bruker("Z2"),
            kreverToTrinn = false,
        )
    }

    private fun hentBehov(behandling: Behandling): Avklaringsbehov? =
        Avklaringsbehovene(InMemoryAvklaringsbehovRepository, behandling.id)
            .hentBehovForDefinisjon(Definisjon.VURDER_SØKNAD_UTENLANDSOPPHOLD)
}
