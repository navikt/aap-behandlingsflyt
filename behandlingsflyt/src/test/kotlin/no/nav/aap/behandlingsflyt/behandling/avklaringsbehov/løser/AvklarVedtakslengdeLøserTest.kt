package no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løser

import no.nav.aap.behandlingsflyt.SYSTEMBRUKER
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.AvklaringsbehovKontekst
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løsning.AvklarVedtakslengdeLøsning
import no.nav.aap.behandlingsflyt.behandling.underveis.regler.ÅrMedHverdager
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.vedtakslengde.VedtakslengdeVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.vedtakslengde.VedtakslengdeVurderingDto
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.vedtakslengde.VedtakslengdeÅrsak
import no.nav.aap.behandlingsflyt.help.opprettInMemorySak
import no.nav.aap.behandlingsflyt.kontrakt.behandling.TypeBehandling
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.Behandling
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.VurderingsbehovMedPeriode
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.VurderingsbehovOgÅrsak
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.ÅrsakTilOpprettelse
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.Vurderingsbehov
import no.nav.aap.behandlingsflyt.test.desember
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryBehandlingRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryVedtakslengdeRepository
import no.nav.aap.behandlingsflyt.test.januar
import no.nav.aap.behandlingsflyt.test.juni
import no.nav.aap.behandlingsflyt.behandling.vilkaarsoppsummering.VedtakslengdeBeslutningerPåskrudd
import no.nav.aap.behandlingsflyt.test.AlleAvskruddUnleash
import no.nav.aap.behandlingsflyt.unleash.UnleashGateway
import no.nav.aap.komponenter.httpklient.exception.UgyldigForespørselException
import no.nav.aap.komponenter.verdityper.Bruker
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.Instant
import java.time.LocalDate

class AvklarVedtakslengdeLøserTest {
    private val vedtattSluttdato = 31 desember 2026

    @Test
    fun `krever vurdering når jobben har bedt om manuell vurdering`() {
        val behandling = revurdering(ÅrsakTilOpprettelse.UTVID_VEDTAKSLENGDE)

        assertThrows<UgyldigForespørselException> { løs(behandling) }
        assertThat(historikk(behandling)).containsExactly(vedtattSluttdato to null)
    }

    @Test
    fun `godtar at sluttdatoen beholdes når jobben har bedt om manuell vurdering`() {
        val behandling = revurdering(ÅrsakTilOpprettelse.UTVID_VEDTAKSLENGDE)

        løs(behandling, vurdering(vedtattSluttdato))

        assertThat(historikk(behandling))
            .containsExactly(vedtattSluttdato to null, vedtattSluttdato to vedtattSluttdato)
    }

    @Test
    fun `krever ikke vurdering når sluttdatoen allerede er forlenget automatisk i behandlingen`() {
        val behandling = revurdering(ÅrsakTilOpprettelse.UTVID_VEDTAKSLENGDE)
        val nySluttdato = 30 juni 2027
        InMemoryVedtakslengdeRepository.lagre(
            behandling.id,
            InMemoryVedtakslengdeRepository.hentHvisEksisterer(behandling.id)!!.vurderinger +
                    automatisk(behandling, nySluttdato, Instant.parse("2026-12-10T12:00:00Z"))
        )

        løs(behandling)

        assertThat(historikk(behandling))
            .containsExactly(vedtattSluttdato to null, nySluttdato to vedtattSluttdato)
    }

    @Test
    fun `krever ikke vurdering når saksbehandler har opprettet behandlingen`() {
        val behandling = revurdering(ÅrsakTilOpprettelse.MANUELL_OPPRETTELSE)

        løs(behandling)

        assertThat(historikk(behandling)).containsExactly(vedtattSluttdato to null)
    }

    @Test
    fun `krever ikke vurdering når toggelen er av`() {
        val behandling = revurdering(ÅrsakTilOpprettelse.UTVID_VEDTAKSLENGDE)

        løs(behandling, unleashGateway = AlleAvskruddUnleash)

        assertThat(historikk(behandling)).containsExactly(vedtattSluttdato to null)
    }

    private fun løs(
        behandling: Behandling,
        vararg vurderinger: VedtakslengdeVurderingDto,
        unleashGateway: UnleashGateway = VedtakslengdeBeslutningerPåskrudd
    ) = AvklarVedtakslengdeLøser(InMemoryVedtakslengdeRepository, InMemoryBehandlingRepository, unleashGateway).løs(
        AvklaringsbehovKontekst(Bruker("Z999999"), behandling.flytKontekst()),
        AvklarVedtakslengdeLøsning(vurderinger.toList())
    )

    private fun historikk(behandling: Behandling) =
        InMemoryVedtakslengdeRepository.hentHvisEksisterer(behandling.id)!!.historikk()
            .map { it.vurdering.sluttdato to it.forrigeSluttdato }

    private fun revurdering(årsak: ÅrsakTilOpprettelse): Behandling {
        val sak = opprettInMemorySak(1 januar 2026)
        val forrige = InMemoryBehandlingRepository.opprettBehandling(
            sakId = sak.id,
            typeBehandling = TypeBehandling.Førstegangsbehandling,
            forrigeBehandlingId = null,
            vurderingsbehovOgÅrsak = VurderingsbehovOgÅrsak(emptyList(), ÅrsakTilOpprettelse.SØKNAD)
        )
        val behandling = InMemoryBehandlingRepository.opprettBehandling(
            sakId = sak.id,
            typeBehandling = TypeBehandling.Revurdering,
            forrigeBehandlingId = forrige.id,
            vurderingsbehovOgÅrsak = VurderingsbehovOgÅrsak(
                listOf(VurderingsbehovMedPeriode(Vurderingsbehov.VEDTAKSLENGDE_MANUELT)), årsak
            )
        )
        val vedtatt = automatisk(forrige, vedtattSluttdato, Instant.parse("2026-01-02T12:00:00Z"))
        InMemoryVedtakslengdeRepository.lagre(forrige.id, listOf(vedtatt))
        InMemoryVedtakslengdeRepository.kopier(forrige.id, behandling.id)
        return behandling
    }

    private fun automatisk(behandling: Behandling, sluttdato: LocalDate, opprettet: Instant) = VedtakslengdeVurdering(
        sluttdato = sluttdato,
        utvidetMed = ÅrMedHverdager.FØRSTE_ÅR,
        årsaker = listOf(VedtakslengdeÅrsak.AUTOMATISK),
        vurdertAv = SYSTEMBRUKER,
        vurdertIBehandling = behandling.id,
        opprettet = opprettet,
        begrunnelse = "Automatisk vurdert"
    )

    private fun vurdering(sluttdato: LocalDate) = VedtakslengdeVurderingDto(
        fom = sluttdato,
        tom = sluttdato,
        begrunnelse = "Beholder sluttdatoen",
        sluttdato = sluttdato,
        årsaker = listOf(VedtakslengdeÅrsak.MAKS_ETT_ÅR)
    )
}
