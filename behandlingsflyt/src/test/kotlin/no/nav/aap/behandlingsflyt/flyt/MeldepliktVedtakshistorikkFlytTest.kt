package no.nav.aap.behandlingsflyt.flyt

import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løsning.AvklarVedtakslengdeLøsning
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.kontrakt.statistikk.Utfall
import no.nav.aap.behandlingsflyt.kontrakt.statistikk.Vurderingsbehov
import no.nav.aap.behandlingsflyt.repository.behandling.BehandlingRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.delvurdering.underveis.UnderveisRepositoryImpl
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.ÅrsakTilOpprettelse
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.Sak
import no.nav.aap.behandlingsflyt.test.LokalUnleash
import no.nav.aap.behandlingsflyt.test.fixedClock
import no.nav.aap.komponenter.dbconnect.transaction
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.meldeplikt.MeldepliktStatus
import no.nav.aap.meldeplikt.MeldeperiodeRepositoryImpl
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Vedtakstidspunkt settes av motoren til nå. For å simulere vedtak fattet på ulike datoer flyttes
 * vedtakstidspunktet bakover i databasen etter hver behandling.
 */
class MeldepliktVedtakshistorikkFlytTest : AbstraktFlytOrkestratorTest(LokalUnleash::class) {

    override fun klokke(): Clock = fixedClock(LocalDate.of(2026, 12, 10))

    @Test
    fun `stans over flere meldeperioder og gjeninnvilgelse med tilbakevirkning gir ikke meldeplikt før gjeninnvilgelsen`() {
        val iDag = LocalDate.now(klokke())
        val sak = happyCaseFørstegangsbehandling(fom = iDag.minusWeeks(20), sendMeldekort = false)
        val førstegangsbehandling = hentSisteOpprettedeBehandlingForSak(sak.id)
        settVedtakstidspunkt(førstegangsbehandling.id, sak.rettighetsperiode.fom.minusDays(30).atTime(12, 0))

        val meldeperioder = dataSource.transaction { connection ->
            MeldeperiodeRepositoryImpl(connection)
                .hentMeldeperioder(førstegangsbehandling.id, Periode(sak.rettighetsperiode.fom, iDag.plusWeeks(4)))
        }.sortedBy { it.fom }
        assertThat(meldeperioder.size).isGreaterThan(6)

        // Bruker melder seg for 2. og 3. meldeperiode.
        listOf(meldeperioder[0], meldeperioder[1]).forEach { meldeperiode ->
            sak.sendInnMeldekort(
                timerArbeidet = meldeperiode.dager().associateWith { 0.0 },
                mottattTidspunkt = meldeperiode.tom.plusDays(1).atTime(8, 0),
            )
        }
        motor.kjørJobber()
        flyttMeldekortvedtakTil(sak, meldeperioder[2].fom.atTime(12, 0))

        // Stans fra 4. meldeperiode, vedtatt dagen før.
        val stansdato = meldeperioder[3].fom
        val stans = sak.opprettManuellRevurdering(listOf(Vurderingsbehov.SYKDOM_ARBEVNE_BEHOV_FOR_BISTAND))
            .løsSykdom(stansdato, vissVarighet = false, erOppfylt = false, erNedsettelseIArbeidsevneMerEnnYrkesskadeGrense = false)
            .løsBistand(stansdato, erOppfylt = false, erBehovForArbeidsrettetTiltak = false)
            .løsOvergangArbeid(utfall = no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Utfall.IKKE_OPPFYLT, fom = stansdato)
            .løsSykdomsvurderingBrev()
            .bekreftVurderinger()
            .fattVedtak()
        settVedtakstidspunkt(stans.id, stansdato.minusDays(1).atTime(12, 0))

        // Gjeninnvilges i dag med virkning fra stansdato.
        val gjeninnvilgelse = sak.opprettManuellRevurdering(listOf(Vurderingsbehov.SYKDOM_ARBEVNE_BEHOV_FOR_BISTAND))
            .løsSykdom(stansdato)
            .løsBistand(stansdato)
            .løsSykdomsvurderingBrev()
            .bekreftVurderinger()
            .medKontekst {
                if (avklaringsbehovSomMåLøses.any { it.definisjon == Definisjon.AVKLAR_VEDTAKSLENGDE }) {
                    behandling.løsAvklaringsBehov(AvklarVedtakslengdeLøsning(løsningerForPerioder = emptyList()))
                }
            }
            .løsOppholdskrav(stansdato)

        val statusPerMeldeperiode = dataSource.transaction { connection ->
            UnderveisRepositoryImpl(connection).hent(gjeninnvilgelse.id).perioder
                .groupBy { it.meldePeriode.fom }
                .mapValues { (_, perioder) -> perioder.mapNotNull { it.meldepliktStatus }.toSet() }
        }

        assertThat(statusPerMeldeperiode[meldeperioder[0].fom])
            .containsOnly(MeldepliktStatus.FØRSTE_MELDEPERIODE_MED_RETT)
        assertThat(statusPerMeldeperiode[meldeperioder[1].fom]).containsOnly(MeldepliktStatus.MELDT_SEG)
        assertThat(statusPerMeldeperiode[meldeperioder[2].fom]).containsOnly(MeldepliktStatus.MELDT_SEG)
        meldeperioder.drop(3).filter { it.fom <= iDag }.forEach { meldeperiode ->
            assertThat(statusPerMeldeperiode[meldeperiode.fom])
                .`as`("meldeperiode $meldeperiode er før gjeninnvilgelsen og skal ikke kreve meldeplikt")
                .containsOnly(MeldepliktStatus.FØR_VEDTAK)
        }
        // Gjeninnvilgelsen regnes som vedtatt i dag og gir meldeplikt fra første meldeperiode som starter etter i dag.
        val fremtidigeMeldeperioder = meldeperioder.filter { it.fom > iDag }
        assertThat(fremtidigeMeldeperioder).isNotEmpty
        fremtidigeMeldeperioder.forEach { meldeperiode ->
            assertThat(statusPerMeldeperiode[meldeperiode.fom].orEmpty())
                .`as`("meldeperiode $meldeperiode starter etter gjeninnvilgelsen")
                .doesNotContain(MeldepliktStatus.FØR_VEDTAK)
        }
    }

    private fun settVedtakstidspunkt(behandlingId: BehandlingId, vedtakstidspunkt: LocalDateTime) {
        dataSource.transaction { connection ->
            connection.execute("UPDATE VEDTAK SET vedtakstidspunkt = ? WHERE behandling_id = ?") {
                setParams {
                    setLocalDateTime(1, vedtakstidspunkt)
                    setLong(2, behandlingId.toLong())
                }
                setResultValidator { rowsUpdated -> require(rowsUpdated == 1) }
            }
        }
    }

    /** Meldekortbehandlinger endrer ikke rett, men må ligge før stansen i tid som i virkeligheten. */
    private fun flyttMeldekortvedtakTil(sak: Sak, tidspunkt: LocalDateTime) {
        val meldekortbehandlinger = dataSource.transaction(readOnly = true) { connection ->
            BehandlingRepositoryImpl(connection).hentAlleFor(sak.id)
                .filter { it.årsakTilOpprettelse == ÅrsakTilOpprettelse.MELDEKORT }
        }
        meldekortbehandlinger.forEach { behandling ->
            dataSource.transaction { connection ->
                connection.execute("UPDATE VEDTAK SET vedtakstidspunkt = ? WHERE behandling_id = ?") {
                    setParams {
                        setLocalDateTime(1, tidspunkt)
                        setLong(2, behandling.id.toLong())
                    }
                }
            }
        }
    }
}
