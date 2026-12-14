package no.nav.aap.behandlingsflyt.behandling.vedtak

import no.nav.aap.behandlingsflyt.faktagrunnlag.Faktagrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.underveis.ArbeidsGradering
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.underveis.Underveisperiode
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.underveis.UnderveisÅrsak
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.RettighetsType
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Utfall
import no.nav.aap.behandlingsflyt.help.opprettInMemorySakOgBehandling
import no.nav.aap.behandlingsflyt.kontrakt.behandling.TypeBehandling
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.Behandling
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.VurderingsbehovMedPeriode
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.VurderingsbehovOgÅrsak
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.ÅrsakTilOpprettelse
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.Vurderingsbehov
import no.nav.aap.behandlingsflyt.test.desember
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryBehandlingRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryUnderveisRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryVedtakRepository
import no.nav.aap.behandlingsflyt.test.januar
import no.nav.aap.behandlingsflyt.test.november
import no.nav.aap.behandlingsflyt.test.september
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Dagsatser
import no.nav.aap.komponenter.verdityper.Prosent
import no.nav.aap.komponenter.verdityper.TimerArbeid
import no.nav.aap.meldeplikt.MeldepliktStatus
import no.nav.aap.meldeplikt.VedtakMedRett
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.math.BigDecimal

class VedtakServiceTest {
    private val vedtakService =
        VedtakService(InMemoryVedtakRepository, InMemoryBehandlingRepository, InMemoryUnderveisRepository)

    @Test
    fun `vedtakshistorikk for meldeplikt tar med fattede ytelsesvedtak, men ikke meldekortbehandlinger`() {
        val (sak, førstegangsbehandling) = opprettInMemorySakOgBehandling()
        lagreUnderveis(førstegangsbehandling.id, Periode(30 november 2026, 31 januar 2027) to RettighetsType.BISTANDSBEHOV)
        InMemoryVedtakRepository.lagre(førstegangsbehandling.id, (1 september 2026).atTime(12, 0), null)

        val meldekortbehandling = opprettRevurdering(førstegangsbehandling, Vurderingsbehov.MOTTATT_MELDEKORT)
        lagreUnderveis(meldekortbehandling.id, Periode(30 november 2026, 31 januar 2027) to RettighetsType.BISTANDSBEHOV)
        InMemoryVedtakRepository.lagre(meldekortbehandling.id, (14 desember 2026).atTime(12, 0), null)

        val revurdering = opprettRevurdering(meldekortbehandling, Vurderingsbehov.HELHETLIG_VURDERING)
        lagreUnderveis(
            revurdering.id,
            Periode(16 november 2026, 20 januar 2027) to RettighetsType.BISTANDSBEHOV,
            Periode(21 januar 2027, 31 januar 2027) to null,
        )
        InMemoryVedtakRepository.lagre(revurdering.id, (15 desember 2026).atTime(12, 0), null)

        val åpenRevurdering = opprettRevurdering(revurdering, Vurderingsbehov.HELHETLIG_VURDERING)
        lagreUnderveis(åpenRevurdering.id, Periode(16 november 2026, 31 januar 2027) to RettighetsType.BISTANDSBEHOV)

        val historikk = vedtakService.vedtakshistorikkForMeldeplikt(sak)

        assertThat(historikk).containsExactly(
            VedtakMedRett((1 september 2026).atTime(12, 0), listOf(Periode(30 november 2026, 31 januar 2027))),
            VedtakMedRett((15 desember 2026).atTime(12, 0), listOf(Periode(16 november 2026, 20 januar 2027))),
        )
    }

    private fun opprettRevurdering(forrige: Behandling, vurderingsbehov: Vurderingsbehov): Behandling =
        InMemoryBehandlingRepository.opprettBehandling(
            forrige.sakId,
            TypeBehandling.Revurdering,
            forrige.id,
            vurderingsbehovOgÅrsak = VurderingsbehovOgÅrsak(
                vurderingsbehov = listOf(VurderingsbehovMedPeriode(vurderingsbehov)),
                årsak = ÅrsakTilOpprettelse.MANUELL_OPPRETTELSE,
            )
        )

    private fun lagreUnderveis(behandlingId: BehandlingId, vararg perioder: Pair<Periode, RettighetsType?>) {
        InMemoryUnderveisRepository.lagre(
            behandlingId,
            perioder.map { (periode, rettighetsType) -> underveisperiode(periode, rettighetsType) },
            object : Faktagrunnlag {}
        )
    }

    private fun underveisperiode(periode: Periode, rettighetsType: RettighetsType?) = Underveisperiode(
        periode = periode,
        meldePeriode = periode,
        utfall = if (rettighetsType != null) Utfall.OPPFYLT else Utfall.IKKE_OPPFYLT,
        rettighetsType = rettighetsType,
        avslagsårsak = if (rettighetsType != null) null else UnderveisÅrsak.IKKE_GRUNNLEGGENDE_RETT,
        grenseverdi = Prosent(60),
        institusjonsoppholdReduksjon = Prosent(0),
        arbeidsgradering = ArbeidsGradering(
            totaltAntallTimer = TimerArbeid(BigDecimal.ZERO),
            andelArbeid = Prosent.`0_PROSENT`,
            fastsattArbeidsevne = Prosent.`0_PROSENT`,
            gradering = Prosent.`0_PROSENT`,
            opplysningerMottatt = null,
        ),
        trekk = Dagsatser(0),
        brukerAvKvoter = emptySet(),
        meldepliktStatus = MeldepliktStatus.MELDT_SEG,
        meldepliktGradering = Prosent.`0_PROSENT`,
    )
}
