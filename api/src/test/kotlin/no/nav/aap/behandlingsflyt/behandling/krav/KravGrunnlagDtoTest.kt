package no.nav.aap.behandlingsflyt.behandling.krav

import no.nav.aap.behandlingsflyt.behandling.avslag11_27.Avslag11_27Grunnlag
import no.nav.aap.behandlingsflyt.behandling.avslag11_27.Avslag11_27Vurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Kravreferanse
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.RelevantSøknadKrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Søknadsdato
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.SøknadsdatoÅrsak
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Tilleggsopplysning
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.komponenter.verdityper.Bruker
import no.nav.aap.krav.KravOgAvslag11_27
import no.nav.aap.verdityper.dokument.JournalpostId
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate

class KravGrunnlagDtoTest {
    private val behandlingId = BehandlingId(1L)
    private val bruker = Bruker("Z123456")

    @Test
    fun `relevant krav med avslag etter 11-27 får harAvslag11_27 sann`() {
        val medAvslag = krav(LocalDate.of(2026, 1, 1))
        val utenAvslag = krav(LocalDate.of(2026, 2, 1))
        val kravOgAvslag = KravOgAvslag11_27(
            KravGrunnlag(setOf(medAvslag, utenAvslag)),
            Avslag11_27Grunnlag(setOf(vurdering(medAvslag, skalAvslås = true))),
        )

        assertThat((medAvslag.somDto(kravOgAvslag) as RelevantKravDto).harAvslag11_27).isTrue()
        assertThat((utenAvslag.somDto(kravOgAvslag) as RelevantKravDto).harAvslag11_27).isFalse()
    }

    @Test
    fun `relevant krav der avslaget er fjernet eller aldri satt får harAvslag11_27 usann`() {
        val krav = krav(LocalDate.of(2026, 1, 1))
        val utenGrunnlag = KravOgAvslag11_27(KravGrunnlag(setOf(krav)), null)
        val avslagFjernet = KravOgAvslag11_27(
            KravGrunnlag(setOf(krav)),
            Avslag11_27Grunnlag(setOf(vurdering(krav, skalAvslås = false))),
        )

        assertThat((krav.somDto(utenGrunnlag) as RelevantKravDto).harAvslag11_27).isFalse()
        assertThat((krav.somDto(avslagFjernet) as RelevantKravDto).harAvslag11_27).isFalse()
    }

    @Test
    fun `tilleggsopplysning mappes uendret`() {
        val tilleggsopplysning = Tilleggsopplysning(
            referanse = Kravreferanse.ny(),
            journalpostId = JournalpostId("JP-2"),
            vurdertAv = bruker,
            begrunnelse = "Tilleggsopplysning",
            vurdertIBehandling = behandlingId,
            opprettet = Instant.parse("2026-01-01T00:00:00Z"),
        )

        val dto = tilleggsopplysning.somDto(KravOgAvslag11_27(KravGrunnlag(emptySet()), null))

        assertThat(dto).isInstanceOf(TilleggsopplysningDto::class.java)
    }

    private fun krav(dato: LocalDate) = RelevantSøknadKrav(
        referanse = Kravreferanse.ny(),
        journalpostId = JournalpostId("JP-${dato.dayOfMonth}-${dato.monthValue}"),
        vurdertAv = bruker,
        begrunnelse = "Krav",
        vurdertIBehandling = behandlingId,
        opprettet = Instant.parse("2026-01-01T00:00:00Z"),
        søknadsdato = Søknadsdato(dato, SøknadsdatoÅrsak.SøknadMottatt, "Mottatt"),
        overstyrMuligRettFra = null,
        muligRettFra = dato,
    )

    private fun vurdering(krav: RelevantSøknadKrav, skalAvslås: Boolean) = Avslag11_27Vurdering(
        referanse = krav.referanse,
        vurdertIBehandling = behandlingId,
        opprettet = Instant.parse("2026-01-02T00:00:00Z"),
        vurdertAv = bruker,
        begrunnelse = "Vurdering",
        harAnnenFullYtelse = false,
        skalAvslås1127 = skalAvslås,
    )
}
