package no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.stønadsperiode

import no.nav.aap.behandlingsflyt.SYSTEMBRUKER
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Avslagsårsak
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Kravreferanse
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.RelevantSøknadKrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Søknadsdato
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.SøknadsdatoÅrsak
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryKravRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryStønadsperiodeRepository
import no.nav.aap.komponenter.tidslinje.Tidslinje
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.verdityper.dokument.JournalpostId
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate

class NyeStønadsperioderTest {
    private val nye = NyeStønadsperioder(InMemoryKravRepository, InMemoryStønadsperiodeRepository)
    private val definisjon = Definisjon.AVKLAR_LOVVALG_MEDLEMSKAP

    private val første = LocalDate.of(2025, 1, 1)
    private val andre = LocalDate.of(2026, 1, 1)
    private val rettighetsperiode = Periode(første, LocalDate.of(2030, 12, 31))

    @Test
    fun `krav som ikke fantes i forrige behandling er ny stønadsperiode`() {
        val (forrige, denne) = BehandlingId(61_001) to BehandlingId(61_002)
        val kravA = krav(forrige, første)
        lagre(forrige, kravA to RelevantKravType.NY_STØNADSPERIODE)
        lagre(denne, kravA to RelevantKravType.NY_STØNADSPERIODE, krav(denne, andre) to RelevantKravType.NY_STØNADSPERIODE)

        assertThat(fraDato(denne, forrige)).containsExactly(andre)
    }

    @Test
    fun `uendrede krav gir ingen ny stønadsperiode`() {
        val (forrige, denne) = BehandlingId(61_011) to BehandlingId(61_012)
        val kravA = krav(forrige, første)
        lagre(forrige, kravA to RelevantKravType.NY_STØNADSPERIODE)
        lagre(denne, kravA to RelevantKravType.NY_STØNADSPERIODE)

        assertThat(fraDato(denne, forrige)).isEmpty()
    }

    @Test
    fun `uten forrige behandling er ingenting ny stønadsperiode`() {
        val denne = BehandlingId(61_021)
        lagre(denne, krav(denne, første) to RelevantKravType.NY_STØNADSPERIODE)

        assertThat(fraDato(denne, forrige = null)).isEmpty()
    }

    @Test
    fun `gjeninntreden etter opphør er ny stønadsperiode`() {
        val (forrige, denne) = BehandlingId(61_031) to BehandlingId(61_032)
        val kravA = krav(forrige, første)
        lagre(forrige, kravA to RelevantKravType.NY_STØNADSPERIODE)
        lagre(
            denne,
            kravA to RelevantKravType.NY_STØNADSPERIODE,
            krav(denne, andre) to RelevantKravType.GJENINNTREDEN_ETTER_OPPHØR,
        )

        assertThat(fraDato(denne, forrige)).containsExactly(andre)
    }

    @Test
    fun `gjenopptak etter stans er ikke ny stønadsperiode for definisjoner uten vilkår`() {
        val (forrige, denne) = BehandlingId(61_041) to BehandlingId(61_042)
        val kravA = krav(forrige, første)
        lagre(forrige, kravA to RelevantKravType.NY_STØNADSPERIODE)
        lagre(
            denne,
            kravA to RelevantKravType.NY_STØNADSPERIODE,
            krav(denne, andre) to RelevantKravType.GJENOPPTAK_ETTER_STANS(listOf(Avslagsårsak.IKKE_SYKDOM_SKADE_LYTE)),
        )

        assertThat(fraDato(denne, forrige)).isEmpty()
    }

    @Test
    fun `stønadsperiode utenfor rettighetsperioden regnes ikke med`() {
        val (forrige, denne) = BehandlingId(61_051) to BehandlingId(61_052)
        val kravA = krav(forrige, første)
        lagre(forrige, kravA to RelevantKravType.NY_STØNADSPERIODE)
        lagre(denne, kravA to RelevantKravType.NY_STØNADSPERIODE, krav(denne, andre) to RelevantKravType.NY_STØNADSPERIODE)

        val kunFørsteÅr = Periode(første, andre.minusDays(1))

        assertThat(nye.sidenForrigeBehandling(denne, forrige, kunFørsteÅr, definisjon).segmenter()).isEmpty()
    }

    @Test
    fun `manuell vurdering som starter før den nye stønadsperioden dekker den ikke`() {
        val (forrige, denne) = BehandlingId(61_061) to BehandlingId(61_062)
        val kravA = krav(forrige, første)
        lagre(forrige, kravA to RelevantKravType.NY_STØNADSPERIODE)
        lagre(denne, kravA to RelevantKravType.NY_STØNADSPERIODE, krav(denne, andre) to RelevantKravType.NY_STØNADSPERIODE)
        val nyeStønadsperioder = nye.sidenForrigeBehandling(denne, forrige, rettighetsperiode, definisjon)

        val fraForrigeKrav = Tidslinje(Periode(første, LocalDate.of(2999, 1, 1)), "vurdering")
        val iDenNyeStønadsperioden = Tidslinje(Periode(andre, LocalDate.of(2999, 1, 1)), "vurdering")

        assertThat(nye.udekketAvManuellVurdering(nyeStønadsperioder, fraForrigeKrav).segmenter().map { it.verdi })
            .containsExactly(true)
        assertThat(nye.udekketAvManuellVurdering(nyeStønadsperioder, iDenNyeStønadsperioden).segmenter().map { it.verdi })
            .containsExactly(false)
    }

    private fun fraDato(denne: BehandlingId, forrige: BehandlingId?): List<LocalDate> =
        nye.sidenForrigeBehandling(denne, forrige, rettighetsperiode, definisjon).segmenter().map { it.periode.fom }

    private fun krav(behandlingId: BehandlingId, startDato: LocalDate) = RelevantSøknadKrav(
        referanse = Kravreferanse.ny(),
        journalpostId = JournalpostId(startDato.toString()),
        vurdertAv = SYSTEMBRUKER,
        begrunnelse = "Krav for test",
        vurdertIBehandling = behandlingId,
        opprettet = Instant.now(),
        søknadsdato = Søknadsdato(startDato, SøknadsdatoÅrsak.SøknadMottatt, "Søknad mottatt"),
        overstyrMuligRettFra = null,
        muligRettFra = startDato,
    )

    private fun lagre(behandlingId: BehandlingId, vararg kravOgType: Pair<RelevantSøknadKrav, RelevantKravType>) {
        InMemoryKravRepository.lagre(behandlingId, kravOgType.map { it.first }.toSet())
        InMemoryStønadsperiodeRepository.lagre(
            behandlingId,
            kravOgType.map { (krav, type) ->
                val gjeninntredenEllerGjenopptak =
                    type == RelevantKravType.GJENINNTREDEN_ETTER_OPPHØR || type is RelevantKravType.GJENOPPTAK_ETTER_STANS
                StønadsperiodeVurdering(
                    referanse = krav.referanse,
                    opprettet = Instant.now(),
                    vurdertIBehandling = behandlingId,
                    vurdertAv = SYSTEMBRUKER,
                    begrunnelse = "Stønadsperiode for test",
                    harHattOrdinærSiste52Uker = gjeninntredenEllerGjenopptak,
                    harGjenværendeKvote = gjeninntredenEllerGjenopptak,
                    relevantKravType = type,
                    startDato = krav.muligRettFra,
                )
            }.toSet()
        )
    }
}
