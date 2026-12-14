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
import no.nav.aap.behandlingsflyt.behandling.underveis.regler.Vurdering
import no.nav.aap.behandlingsflyt.behandling.underveis.regler.tomUnderveisInput
import no.nav.aap.behandlingsflyt.test.april
import no.nav.aap.behandlingsflyt.test.februar
import no.nav.aap.behandlingsflyt.test.mai
import no.nav.aap.behandlingsflyt.test.mars
import no.nav.aap.komponenter.tidslinje.Segment
import no.nav.aap.komponenter.tidslinje.StandardSammenslåere
import no.nav.aap.komponenter.tidslinje.Tidslinje
import no.nav.aap.meldeplikt.MeldepliktRegel
import no.nav.aap.meldeplikt.MeldepliktVurdering
import no.nav.aap.meldeplikt.UtledMeldeperiodeRegel
import no.nav.aap.verdityper.dokument.JournalpostId
import java.time.LocalDate

class VedtakServiceTest {
    private companion object {
        val MÅNEDER = listOf(
            "januar", "februar", "mars", "april", "mai", "juni",
            "juli", "august", "september", "oktober", "november", "desember"
        )
    }

    private val vedtakService =
        VedtakService(InMemoryVedtakRepository, InMemoryBehandlingRepository, InMemoryUnderveisRepository)

    @Test
    fun `vedtakshistorikk for meldeplikt tar med fattede vedtak som endrer rett, men ikke behandlinger uten endring`() {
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

    @Test
    fun `automatisk utvidelse av vedtakslengde regnes som vedtak fordi den endrer rett`() {
        val (sak, førstegangsbehandling) = opprettInMemorySakOgBehandling()
        lagreUnderveis(førstegangsbehandling.id, Periode(30 november 2026, 10 januar 2027) to RettighetsType.BISTANDSBEHOV)
        InMemoryVedtakRepository.lagre(førstegangsbehandling.id, (1 september 2026).atTime(12, 0), null)

        val utvidelse = opprettRevurdering(førstegangsbehandling, Vurderingsbehov.UTVID_VEDTAKSLENGDE)
        lagreUnderveis(utvidelse.id, Periode(30 november 2026, 30 mai 2027) to RettighetsType.BISTANDSBEHOV)
        InMemoryVedtakRepository.lagre(utvidelse.id, (15 desember 2026).atTime(12, 0), null)

        val historikk = vedtakService.vedtakshistorikkForMeldeplikt(sak)
        assertThat(historikk).containsExactly(
            VedtakMedRett((1 september 2026).atTime(12, 0), listOf(Periode(30 november 2026, 10 januar 2027))),
            VedtakMedRett((15 desember 2026).atTime(12, 0), listOf(Periode(30 november 2026, 30 mai 2027))),
        )

        val rettighetsperiode = Periode(30 november 2026, 30 mai 2027)
        val statuser = meldepliktPerMeldeperiode(
            rettighetsperiode,
            historikk,
            innsendinger = listOf(14 desember 2026, 28 desember 2026),
            perioderMedRett = listOf(rettighetsperiode),
        )

        // Meldeplikten fortsetter etter opprinnelig sluttdato, fordi utvidelsen ble vedtatt før perioden startet.
        assertThat(statuser[11 januar 2027]).isEqualTo(MeldepliktVurdering.IkkeMeldtSeg)
        assertThat(statuser[25 januar 2027]).isEqualTo(MeldepliktVurdering.IkkeMeldtSeg)
    }

    @Test
    fun `lang stans og gjeninnvilgelse gir ikke meldeplikt for meldeperioder før gjeninnvilgelsen`() {
        val (sak, førstegangsbehandling) = opprettInMemorySakOgBehandling()
        val heleRetten = Periode(30 november 2026, 30 mai 2027)
        val rettFørStans = Periode(30 november 2026, 20 januar 2027)
        val gjeninnvilget = Periode(1 mars 2027, 30 mai 2027)

        lagreUnderveis(førstegangsbehandling.id, heleRetten to RettighetsType.BISTANDSBEHOV)
        InMemoryVedtakRepository.lagre(førstegangsbehandling.id, (1 september 2026).atTime(12, 0), null)

        var forrige = førstegangsbehandling
        fun fattVedtak(vurderingsbehov: Vurderingsbehov, dato: LocalDate, vararg perioder: Pair<Periode, RettighetsType?>) {
            val behandling = opprettRevurdering(forrige, vurderingsbehov)
            lagreUnderveis(behandling.id, *perioder)
            InMemoryVedtakRepository.lagre(behandling.id, dato.atTime(12, 0), null)
            forrige = behandling
        }

        val etterStans = arrayOf(
            rettFørStans to RettighetsType.BISTANDSBEHOV,
            Periode(21 januar 2027, 30 mai 2027) to null,
        )
        val etterGjeninnvilgelse = arrayOf(
            rettFørStans to RettighetsType.BISTANDSBEHOV,
            Periode(21 januar 2027, 28 februar 2027) to null,
            gjeninnvilget to RettighetsType.BISTANDSBEHOV,
        )
        fattVedtak(Vurderingsbehov.MOTTATT_MELDEKORT, 14 desember 2026, heleRetten to RettighetsType.BISTANDSBEHOV)
        fattVedtak(Vurderingsbehov.MOTTATT_MELDEKORT, 11 januar 2027, heleRetten to RettighetsType.BISTANDSBEHOV)
        fattVedtak(Vurderingsbehov.HELHETLIG_VURDERING, 20 januar 2027, *etterStans)
        fattVedtak(Vurderingsbehov.G_REGULERING, 1 februar 2027, *etterStans)
        fattVedtak(Vurderingsbehov.HELHETLIG_VURDERING, 20 april 2027, *etterGjeninnvilgelse)
        fattVedtak(Vurderingsbehov.MOTTATT_MELDEKORT, 3 mai 2027, *etterGjeninnvilgelse)

        val historikk = vedtakService.vedtakshistorikkForMeldeplikt(sak)
        assertThat(historikk.map { it.vedtakstidspunkt.toLocalDate() })
            .containsExactly(1 september 2026, 20 januar 2027, 20 april 2027)

        val statuser = meldepliktPerMeldeperiode(
            Periode(16 november 2026, 30 mai 2027),
            historikk,
            innsendinger = listOf(14 desember 2026, 28 desember 2026, 11 januar 2027, 3 mai 2027),
            perioderMedRett = listOf(rettFørStans, gjeninnvilget),
        )

        assertThat(statuser[30 november 2026]).isEqualTo(MeldepliktVurdering.FørsteMeldeperiodeMedRett)
        assertThat(statuser[25 januar 2027]).isEqualTo(MeldepliktVurdering.UtenRett)
        listOf(8 mars 2027, 22 mars 2027, 5 april 2027, 19 april 2027).forEach {
            assertThat(statuser[it]).`as`("meldeperiode fra $it").isEqualTo(MeldepliktVurdering.FørVedtak)
        }
        assertThat(statuser[3 mai 2027]).isEqualTo(MeldepliktVurdering.MeldtSeg(JournalpostId("3 mai 2027"), 3 mai 2027))
        assertThat(statuser[17 mai 2027]).isEqualTo(MeldepliktVurdering.IkkeMeldtSeg)
    }

    /** Meldepliktvurderingen for hver meldeperiode, nøklet på første dag i meldeperioden. */
    private fun meldepliktPerMeldeperiode(
        rettighetsperiode: Periode,
        historikk: List<VedtakMedRett>,
        innsendinger: List<LocalDate>,
        perioderMedRett: List<Periode>,
    ): Map<LocalDate, MeldepliktVurdering?> {
        val input = tomUnderveisInput(
            rettighetsperiode = rettighetsperiode,
            vedtaksdatoFørstegangsbehandling = 1 september 2026,
            innsendingsTidspunkt = innsendinger.associateWith { JournalpostId(it.tilTekst()) },
        ).copy(vedtakshistorikk = historikk)
        val vurderinger = Tidslinje(rettighetsperiode, Vurdering(fårAapEtter = null))
            .kombiner(
                Tidslinje(perioderMedRett.map { Segment(it, Vurdering(fårAapEtter = RettighetsType.BISTANDSBEHOV)) }),
                StandardSammenslåere.prioriterHøyreSideCrossJoin()
            )
        val vurdert = MeldepliktRegel().vurder(input, UtledMeldeperiodeRegel().vurder(input, vurderinger))
        return input.meldeperioder.associate { meldeperiode ->
            meldeperiode.fom to vurdert.segment(meldeperiode.fom)?.verdi?.meldepliktVurdering
        }
    }

    private fun LocalDate.tilTekst() = "${dayOfMonth} ${MÅNEDER[monthValue - 1]} $year"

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
