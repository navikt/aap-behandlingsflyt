package no.nav.aap.krav

import no.nav.aap.behandlingsflyt.behandling.avslag11_27.Avslag11_27Grunnlag
import no.nav.aap.behandlingsflyt.behandling.avslag11_27.Avslag11_27Vurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Kravreferanse
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.MigrertRettighetstype
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.RelevantMigrertKrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.RelevantSøknadKrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Søknadsdato
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.SøknadsdatoÅrsak
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.komponenter.verdityper.Bruker
import no.nav.aap.verdityper.dokument.JournalpostId
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate

class KravOgAvslag11_27Test {
    private val behandlingId = BehandlingId(1L)
    private val bruker = Bruker("Z123456")
    private val datoA = LocalDate.of(2026, 1, 1)
    private val datoB = LocalDate.of(2026, 2, 1)
    private val datoC = LocalDate.of(2026, 3, 1)

    @Test
    fun `ingen krav gir tomme lister`() {
        val kravOgAvslag = KravOgAvslag11_27(KravGrunnlag(emptySet()), null)

        assertThat(kravOgAvslag.relevanteSøknadskravSortert()).isEmpty()
        assertThat(kravOgAvslag.ikkeAvslåtteKrav()).isEmpty()
        assertThat(kravOgAvslag.kravSomMåAvslås()).isEmpty()
    }

    @Test
    fun `ett krav uten avslag er ikke avslått og må ikke avslås`() {
        val krav = krav(datoA)
        val kravOgAvslag = kravOgAvslag(setOf(krav))

        assertThat(kravOgAvslag.ikkeAvslåtteKrav()).containsExactly(krav)
        assertThat(kravOgAvslag.kravSomMåAvslås()).isEmpty()
    }

    @Test
    fun `avslått første krav og ikke avslått siste krav gir ingen krav som må avslås`() {
        val første = krav(datoA)
        val siste = krav(datoB)

        assertThat(kravOgAvslag(setOf(første, siste), vurdering(første, true)).kravSomMåAvslås()).isEmpty()
    }

    @Test
    fun `to ikke avslåtte krav krever avslag på det første`() {
        val første = krav(datoA)
        val siste = krav(datoB)

        assertThat(kravOgAvslag(setOf(første, siste)).kravSomMåAvslås()).containsExactly(første)
    }

    @Test
    fun `ikke avslått første krav og avslått siste krav krever avslag på det første`() {
        val første = krav(datoA)
        val siste = krav(datoB)

        assertThat(kravOgAvslag(setOf(første, siste), vurdering(siste, true)).kravSomMåAvslås())
            .containsExactly(første)
    }

    @Test
    fun `tre krav der bare det siste er ikke avslått gir ingen krav som må avslås`() {
        val første = krav(datoA)
        val andre = krav(datoB)
        val siste = krav(datoC)

        assertThat(kravOgAvslag(setOf(første, andre, siste), vurdering(første, true), vurdering(andre, true))
            .kravSomMåAvslås()).isEmpty()
    }

    @Test
    fun `nyeste vurdering per referanse avgjør om kravet er avslått`() {
        val første = krav(datoA)
        val siste = krav(datoB)
        val eldreAvslag = vurdering(første, true, Instant.parse("2026-01-02T00:00:00Z"))
        val nyereVurderingUtenAvslag = vurdering(første, false, Instant.parse("2026-01-03T00:00:00Z"))
        val kravOgAvslag = kravOgAvslag(setOf(første, siste), eldreAvslag, nyereVurderingUtenAvslag)

        assertThat(kravOgAvslag.ikkeAvslåtteKrav()).containsExactly(første, siste)
        assertThat(kravOgAvslag.kravSomMåAvslås()).containsExactly(første)
    }

    @Test
    fun `null og false for skalAvslås regnes som ikke avslåtte krav`() {
        val første = krav(datoA)
        val siste = krav(datoB)

        val kravOgAvslag = kravOgAvslag(setOf(første, siste), vurdering(første, null), vurdering(siste, false))

        assertThat(kravOgAvslag.ikkeAvslåtteKrav()).containsExactly(første, siste)
        assertThat(kravOgAvslag.kravSomMåAvslås()).containsExactly(første)
    }

    @Test
    fun `harFlereIkkeAvslåtteKrav er sann bare når mer enn ett krav mangler avslag`() {
        val første = krav(datoA)
        val siste = krav(datoB)

        assertThat(kravOgAvslag(emptySet()).harFlereIkkeAvslåtteKrav()).isFalse()
        assertThat(kravOgAvslag(setOf(første)).harFlereIkkeAvslåtteKrav()).isFalse()
        assertThat(kravOgAvslag(setOf(første, siste)).harFlereIkkeAvslåtteKrav()).isTrue()
        assertThat(kravOgAvslag(setOf(første, siste), vurdering(første, true)).harFlereIkkeAvslåtteKrav()).isFalse()
        // Avslag på det siste kravet løser ikke A1 når det første står uten avslag: brudd på A2, ikke A1.
        assertThat(kravOgAvslag(setOf(første, siste), vurdering(siste, true)).harFlereIkkeAvslåtteKrav()).isFalse()
    }

    @Test
    fun `migrert krav er ikke med i kravene som vurderes etter paragraf 11-27`() {
        val søknadskrav = krav(datoA)
        val migrertKrav = RelevantMigrertKrav(
            referanse = Kravreferanse.ny(),
            vurdertAv = bruker,
            begrunnelse = "Migrert",
            vurdertIBehandling = behandlingId,
            opprettet = Instant.parse("2026-01-01T00:00:00Z"),
            virkningstidspunktArena = datoA,
            muligRettFra = datoA,
            arenaSaksnummer = "ARENA-1",
            rettighetstype = MigrertRettighetstype.ORDINÆR,
            resterendeKvoteOrdinær = 1,
        )

        val kravOgAvslag = kravOgAvslag(setOf(søknadskrav, migrertKrav))

        assertThat(kravOgAvslag.relevanteSøknadskravSortert()).containsExactly(søknadskrav)
        assertThat(kravOgAvslag.ikkeAvslåtteKrav()).containsExactly(søknadskrav)
    }

    @Test
    fun `avslag fra behandlingen på krav som ikke lenger er relevant er foreldreløst`() {
        val erstattetKrav = krav(datoB)
        val nyttKrav = krav(datoA)
        val kravOgAvslag = kravOgAvslag(setOf(nyttKrav), vurdering(erstattetKrav, true))

        assertThat(kravOgAvslag.nyeKravSomMåVurderesFordiKravErByttetUt(behandlingId)).containsExactly(nyttKrav)
    }

    @Test
    fun `avslag på relevant krav er ikke foreldreløst`() {
        val krav = krav(datoA)
        val kravOgAvslag = kravOgAvslag(setOf(krav), vurdering(krav, true))

        assertThat(kravOgAvslag.nyeKravSomMåVurderesFordiKravErByttetUt(behandlingId)).isEmpty()
    }

    @Test
    fun `vedtatt avslag på krav som ikke lenger er relevant er ikke foreldreløst`() {
        val erstattetKrav = krav(datoB)
        val vedtattAvslag = vurdering(erstattetKrav, true).copy(vurdertIBehandling = BehandlingId(0L))

        assertThat(
            kravOgAvslag(setOf(krav(datoA)), vedtattAvslag).nyeKravSomMåVurderesFordiKravErByttetUt(behandlingId)
        ).isEmpty()
    }

    @Test
    fun `nytt krav er ikke lenger påkrevd å vurdere når det vurderes i tilstanden etter`() {
        val erstattetKrav = krav(datoB)
        val nyttKrav = krav(datoA)
        val før = kravOgAvslag(setOf(nyttKrav), vurdering(erstattetKrav, true))
        val etter = kravOgAvslag(setOf(nyttKrav), vurdering(nyttKrav, false))

        assertThat(før.nyeKravSomMåVurderesFordiKravErByttetUt(behandlingId, etter)).isEmpty()
    }

    @Test
    fun `krav fra tidligere behandling uten vurdering er ikke nytt krav`() {
        val gammeltKrav = krav(datoA).copy(vurdertIBehandling = BehandlingId(0L))

        assertThat(kravOgAvslag(setOf(gammeltKrav)).nyeKravSomMåVurderesFordiKravErByttetUt(behandlingId))
            .isEmpty()
    }

    private fun krav(dato: LocalDate) = RelevantSøknadKrav(
        referanse = Kravreferanse.ny(),
        journalpostId = JournalpostId("JP-${dato.dayOfMonth}"),
        vurdertAv = bruker,
        begrunnelse = "Krav",
        vurdertIBehandling = behandlingId,
        opprettet = Instant.parse("2026-01-01T00:00:00Z"),
        søknadsdato = Søknadsdato(dato, SøknadsdatoÅrsak.SøknadMottatt, "Mottatt"),
        overstyrMuligRettFra = null,
        muligRettFra = dato,
    )

    private fun vurdering(
        krav: RelevantSøknadKrav,
        skalAvslås: Boolean?,
        opprettet: Instant = Instant.parse("2026-01-02T00:00:00Z"),
    ) = Avslag11_27Vurdering(
        referanse = krav.referanse,
        vurdertIBehandling = behandlingId,
        opprettet = opprettet,
        vurdertAv = bruker,
        begrunnelse = "Vurdering",
        harAnnenFullYtelse = false,
        skalAvslås1127 = skalAvslås,
    )

    private fun kravOgAvslag(
        krav: Set<no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravVurdering>,
        vararg vurderinger: Avslag11_27Vurdering,
    ) = KravOgAvslag11_27(KravGrunnlag(krav), Avslag11_27Grunnlag(vurderinger.toSet()))
}
