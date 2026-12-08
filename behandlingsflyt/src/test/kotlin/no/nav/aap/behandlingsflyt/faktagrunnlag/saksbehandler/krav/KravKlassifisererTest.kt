package no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav

import no.nav.aap.behandlingsflyt.SYSTEMBRUKER
import no.nav.aap.behandlingsflyt.faktagrunnlag.dokument.MottattDokument
import no.nav.aap.behandlingsflyt.kontrakt.hendelse.InnsendingReferanse
import no.nav.aap.behandlingsflyt.kontrakt.hendelse.InnsendingType
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.SakId
import no.nav.aap.verdityper.dokument.JournalpostId
import no.nav.aap.verdityper.dokument.Kanal
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

class KravKlassifisererTest {
    private val behandlingId = BehandlingId(1)

    private val krav1 = krav(LocalDate.of(2020, 1, 1))
    private val krav2 = krav(LocalDate.of(2021, 1, 1))
    private val krav3 = krav(LocalDate.of(2025, 1, 1))

    private fun klassifiser(
        søknader: List<MottattDokument>,
        vedtatte: Set<RelevantSøknadKrav> = emptySet(),
        avslåtte: Set<RelevantSøknadKrav> = emptySet(),
    ) = KravKlassifiserer.klassifiser(søknader, vedtatte, emptySet(), avslåtte.map { it.referanse }.toSet())

    // --- Uten avslåtte krav: oppførselen fra før flere krav ble støttet ---

    @Test
    fun `uten vedtatt krav blir eldste søknad krav`() {
        val eldst = søknad(LocalDate.of(2024, 1, 1))
        val nyest = søknad(LocalDate.of(2024, 2, 1))

        val resultat = klassifiser(listOf(nyest, eldst))

        assertThat(resultat.nyeKrav.map { it.søknad }).containsExactly(eldst)
        assertThat(resultat.tilleggsopplysninger).containsExactly(nyest)
        assertThat(resultat.nedgraderteKrav).isEmpty()
    }

    @Test
    fun `søknad etter vedtatt krav blir tilleggsopplysning når ingen krav er avslått`() {
        val søknad = søknad(LocalDate.of(2024, 1, 1))

        val resultat = klassifiser(listOf(søknad), setOf(krav1))

        assertThat(resultat.nyeKrav).isEmpty()
        assertThat(resultat.tilleggsopplysninger).containsExactly(søknad)
    }

    @Test
    fun `søknad eldre enn vedtatt krav overtar, og vedtatt krav nedgraderes`() {
        val søknad = søknad(LocalDate.of(2019, 12, 1))

        val resultat = klassifiser(listOf(søknad), setOf(krav1))

        assertThat(resultat.nyeKrav.map { it.søknad }).containsExactly(søknad)
        assertThat(resultat.nedgraderteKrav).containsExactly(krav1)
    }

    @Test
    fun `søknad mottatt samme dag som vedtatt krav blir tilleggsopplysning`() {
        val søknad = søknad(krav1.søknadsdato.dato)

        val resultat = klassifiser(listOf(søknad), setOf(krav1))

        assertThat(resultat.nyeKrav).isEmpty()
        assertThat(resultat.tilleggsopplysninger).containsExactly(søknad)
    }

    @Test
    fun `overstyring av muligRettFra på vedtatt krav arves av søknad som overtar`() {
        val overstyring = overstyring(LocalDate.of(2019, 6, 1))
        val overstyrtKrav = krav(LocalDate.of(2020, 1, 1), overstyring)
        val søknad = søknad(LocalDate.of(2019, 12, 1))

        val resultat = klassifiser(listOf(søknad), setOf(overstyrtKrav))

        assertThat(resultat.nyeKrav.single().overstyrMuligRettFra).isEqualTo(overstyring)
    }

    @Test
    fun `overstyring fra denne behandlingen gis bare til første nye krav`() {
        val overstyring = overstyring(LocalDate.of(2019, 6, 1))
        val kravFraDenne = krav(LocalDate.of(2020, 1, 1), overstyring)
        val eldst = søknad(LocalDate.of(2024, 1, 1))
        val nyest = søknad(LocalDate.of(2024, 2, 1))

        val resultat = KravKlassifiserer.klassifiser(setOf(eldst, nyest), emptySet(), setOf(kravFraDenne), emptySet())

        assertThat(resultat.nyeKrav.single().overstyrMuligRettFra).isEqualTo(overstyring)
    }

    @Test
    fun `flere enn ett nytt krav fra denne behandlingen gir feil`() {
        val kravA = krav(LocalDate.of(2020, 1, 1))
        val kravB = krav(LocalDate.of(2020, 2, 1))

        assertThatThrownBy {
            KravKlassifiserer.klassifiser(setOf(søknad(LocalDate.of(2024, 1, 1))), emptySet(), setOf(kravA, kravB), emptySet())
        }.hasMessageContaining("høyst ett nytt krav")
    }

    // --- Med avslåtte krav ---

    @Test
    fun `søknad etter avslått krav blir nytt krav, og avslått krav røres ikke`() {
        val søknad = søknad(LocalDate.of(2024, 1, 1))

        val resultat = klassifiser(listOf(søknad), setOf(krav1), avslåtte = setOf(krav1))

        assertThat(resultat.nyeKrav.map { it.søknad }).containsExactly(søknad)
        assertThat(resultat.tilleggsopplysninger).isEmpty()
        assertThat(resultat.nedgraderteKrav).isEmpty()
    }

    @Test
    fun `søknad mottatt samme dag som avslått krav blir tilleggsopplysning`() {
        val søknad = søknad(krav1.søknadsdato.dato)

        val resultat = klassifiser(listOf(søknad), setOf(krav1), avslåtte = setOf(krav1))

        assertThat(resultat.nyeKrav).isEmpty()
        assertThat(resultat.tilleggsopplysninger).containsExactly(søknad)
    }

    @Test
    fun `to søknader etter avslått krav - eldste blir krav, den andre tilleggsopplysning`() {
        val eldst = søknad(LocalDate.of(2024, 1, 1))
        val nyest = søknad(LocalDate.of(2024, 2, 1))

        val resultat = klassifiser(listOf(nyest, eldst), setOf(krav1), avslåtte = setOf(krav1))

        assertThat(resultat.nyeKrav.map { it.søknad }).containsExactly(eldst)
        assertThat(resultat.tilleggsopplysninger).containsExactly(nyest)
    }

    @Test
    fun `1 | 3 | 2 - søknad mellom avslått krav og krav etter det overtar, og krav 2 nedgraderes`() {
        val søknad3 = søknad(LocalDate.of(2020, 6, 1))

        val resultat = klassifiser(listOf(søknad3), setOf(krav1, krav2), avslåtte = setOf(krav1))

        assertThat(resultat.nyeKrav.map { it.søknad }).containsExactly(søknad3)
        assertThat(resultat.nedgraderteKrav).containsExactly(krav2)
    }

    @Test
    fun `søknad mellom to krav blir tilleggsopplysning når kravet før ikke er avslått`() {
        val søknad = søknad(LocalDate.of(2020, 6, 1))

        val resultat = klassifiser(listOf(søknad), setOf(krav1, krav2), avslåtte = setOf(krav2))

        assertThat(resultat.nyeKrav).isEmpty()
        assertThat(resultat.tilleggsopplysninger).containsExactly(søknad)
        assertThat(resultat.nedgraderteKrav).isEmpty()
    }

    @Test
    fun `søknad etter siste krav blir tilleggsopplysning når siste krav ikke er avslått, selv om et tidligere er det`() {
        // K1 avslått, K2 innvilget. Ny kvote-scenariet er utenfor omfanget.
        val søknad = søknad(LocalDate.of(2024, 1, 1))

        val resultat = klassifiser(listOf(søknad), setOf(krav1, krav2), avslåtte = setOf(krav1))

        assertThat(resultat.nyeKrav).isEmpty()
        assertThat(resultat.tilleggsopplysninger).containsExactly(søknad)
    }

    @Test
    fun `K1 avslått, K2 innvilget, K3 avslått - søknad etter K3 blir nytt krav`() {
        val søknad4 = søknad(LocalDate.of(2027, 1, 1))

        val resultat = klassifiser(
            listOf(søknad4), setOf(krav1, krav2, krav3), avslåtte = setOf(krav1, krav3)
        )

        assertThat(resultat.nyeKrav.map { it.søknad }).containsExactly(søknad4)
        assertThat(resultat.nedgraderteKrav).isEmpty()
    }

    @Test
    fun `søknad mellom K2 og K3 overtar ikke K3 når K2 ikke er avslått`() {
        val søknad = søknad(LocalDate.of(2023, 1, 1))

        val resultat = klassifiser(
            listOf(søknad), setOf(krav1, krav2, krav3), avslåtte = setOf(krav1, krav3)
        )

        assertThat(resultat.nyeKrav).isEmpty()
        assertThat(resultat.tilleggsopplysninger).containsExactly(søknad)
    }

    @Test
    fun `søknad eldre enn første krav overtar første krav når det ikke er avslått, uavhengig av andre krav`() {
        val søknad = søknad(LocalDate.of(2019, 12, 1))

        val resultat = klassifiser(listOf(søknad), setOf(krav1, krav2), avslåtte = setOf(krav2))

        assertThat(resultat.nyeKrav.map { it.søknad }).containsExactly(søknad)
        assertThat(resultat.nedgraderteKrav).containsExactly(krav1)
    }

    @Test
    fun `søknad eldre enn første krav gir feil når første krav er avslått`() {
        val søknad = søknad(LocalDate.of(2019, 12, 1))

        assertThatThrownBy { klassifiser(listOf(søknad), setOf(krav1, krav2), avslåtte = setOf(krav1)) }
            .isInstanceOf(IllegalStateException::class.java)
            .hasMessageContaining("[Utviklerfeil]")
            .hasMessageContaining(krav1.referanse.verdi.toString())
    }

    @Test
    fun `søknad eldre enn eneste krav gir feil når kravet er avslått`() {
        val søknad = søknad(LocalDate.of(2019, 12, 1))

        assertThatThrownBy { klassifiser(listOf(søknad), setOf(krav1), avslåtte = setOf(krav1)) }
            .isInstanceOf(IllegalStateException::class.java)
    }

    @Test
    fun `søknad mellom to krav gir feil når kravet den ville overtatt er avslått`() {
        val søknad = søknad(LocalDate.of(2020, 6, 1))

        assertThatThrownBy { klassifiser(listOf(søknad), setOf(krav1, krav2), avslåtte = setOf(krav1, krav2)) }
            .isInstanceOf(IllegalStateException::class.java)
            .hasMessageContaining(krav2.referanse.verdi.toString())
    }

    @Test
    fun `guard gjelder ikke når det avslåtte kravet ikke nedgraderes`() {
        // Søknad etter avslått krav blir nytt krav, uten å nedgradere noe.
        val etter = søknad(LocalDate.of(2024, 1, 1))
        val resultat = klassifiser(listOf(etter), setOf(krav1), avslåtte = setOf(krav1))
        assertThat(resultat.nyeKrav.map { it.søknad }).containsExactly(etter)

        // Uten avslåtte krav overtar en tilbakedatert søknad som før (toggle av).
        val tilbakedatert = søknad(LocalDate.of(2019, 12, 1))
        val utenAvslag = klassifiser(listOf(tilbakedatert), setOf(krav1))
        assertThat(utenAvslag.nedgraderteKrav).containsExactly(krav1)
    }

    @Test
    fun `søknader i flere segmenter gir ett nytt krav per segment, i kronologisk rekkefølge`() {
        val iSegment1 = søknad(LocalDate.of(2020, 6, 1))
        val iSegment3 = søknad(LocalDate.of(2027, 1, 1))

        val resultat = klassifiser(
            listOf(iSegment3, iSegment1), setOf(krav1, krav2, krav3), avslåtte = setOf(krav1, krav3)
        )

        assertThat(resultat.nyeKrav.map { it.søknad }).containsExactly(iSegment1, iSegment3)
        assertThat(resultat.nedgraderteKrav).containsExactly(krav2)
    }

    @Test
    fun `nytt krav som overtar et krav etter avslaget arver overstyring fra det`() {
        val overstyring = overstyring(LocalDate.of(2020, 5, 1))
        val overstyrtKrav2 = krav(LocalDate.of(2021, 1, 1), overstyring)
        val søknad = søknad(LocalDate.of(2020, 6, 1))

        val resultat = klassifiser(listOf(søknad), setOf(krav1, overstyrtKrav2), avslåtte = setOf(krav1))

        assertThat(resultat.nyeKrav.single().overstyrMuligRettFra).isEqualTo(overstyring)
    }

    // --- Bakoverkompatibilitet: uten avslåtte krav skal resultatet være identisk med den gamle algoritmen ---

    @Test
    fun `uten avslåtte krav gir samme resultat som algoritmen før flere krav ble støttet`() {
        val datoer = listOf(
            LocalDate.of(2019, 1, 1), LocalDate.of(2020, 1, 1), LocalDate.of(2020, 6, 1),
            LocalDate.of(2021, 1, 1), LocalDate.of(2022, 1, 1),
        )
        val kravdatoer = listOf(emptyList(), listOf(datoer[1]), listOf(datoer[2]), listOf(datoer[1], datoer[3]))

        var antallScenarier = 0
        for (kravdato in kravdatoer) {
            val vedtatte = kravdato.map { krav(it) }.toSet()
            for (maske in 0 until (1 shl datoer.size)) {
                val søknader = datoer.filterIndexed { i, _ -> maske and (1 shl i) != 0 }.map { søknad(it) }
                val ny = klassifiser(søknader, vedtatte)
                val gammel = gammelKlassifisering(søknader, vedtatte)

                assertThat(ny.nyeKrav.map { it.søknad }).describedAs("nye krav: $kravdato $søknader")
                    .containsExactlyElementsOf(gammel.nyeKrav.map { it.søknad })
                assertThat(ny.tilleggsopplysninger).describedAs("tilleggsopplysninger: $kravdato $søknader")
                    .containsExactlyInAnyOrderElementsOf(gammel.tilleggsopplysninger)
                assertThat(ny.nedgraderteKrav).describedAs("nedgraderte: $kravdato $søknader")
                    .containsExactlyElementsOf(gammel.nedgraderteKrav)
                antallScenarier++
            }
        }
        assertThat(antallScenarier).isEqualTo(4 * 32)
    }

    /** Kopi av logikken i `KravSteg.vurderHelautomatisk` slik den var før flere krav ble støttet. */
    private fun gammelKlassifisering(søknader: List<MottattDokument>, vedtatte: Set<RelevantSøknadKrav>): KravKlassifisering {
        val alleDokumenter = søknader.sortedBy { it.mottattTidspunkt }
        val gjeldendeKravFraForrige = vedtatte.minByOrNull { it.muligRettFra }
        val dokumentSomOvertarSomKrav = if (gjeldendeKravFraForrige != null) {
            alleDokumenter.firstOrNull {
                it.mottattTidspunkt.toLocalDate().isBefore(gjeldendeKravFraForrige.søknadsdato.dato)
            }
        } else null
        val overstyring = dokumentSomOvertarSomKrav?.let { gjeldendeKravFraForrige?.overstyrMuligRettFra }
        val nye = alleDokumenter.filterIndexed { index, dokument ->
            dokumentSomOvertarSomKrav?.referanse == dokument.referanse || (gjeldendeKravFraForrige == null && index == 0)
        }
        return KravKlassifisering(
            nyeKrav = nye.map { NyttKravFraSøknad(it, overstyring) },
            tilleggsopplysninger = alleDokumenter - nye.toSet(),
            nedgraderteKrav = listOfNotNull(gjeldendeKravFraForrige.takeIf { dokumentSomOvertarSomKrav != null }),
        )
    }

    private fun overstyring(dato: LocalDate) = OverstyrMuligRettFra(
        dato = dato,
        årsak = OverstyrMuligRettFraÅrsak.MisvisendeOpplysninger,
        begrunnelse = "Overstyrt",
    )

    private fun krav(mottatt: LocalDate, overstyring: OverstyrMuligRettFra? = null) = RelevantSøknadKrav(
        referanse = Kravreferanse.ny(),
        journalpostId = JournalpostId(UUID.randomUUID().toString()),
        vurdertAv = SYSTEMBRUKER,
        begrunnelse = "Test",
        vurdertIBehandling = behandlingId,
        opprettet = Instant.now(),
        søknadsdato = Søknadsdato(mottatt, SøknadsdatoÅrsak.SøknadMottatt, begrunnelse = "Test"),
        overstyrMuligRettFra = overstyring,
        muligRettFra = overstyring?.dato ?: mottatt,
    )

    private fun søknad(mottatt: LocalDate) = MottattDokument(
        referanse = InnsendingReferanse(InnsendingReferanse.Type.JOURNALPOST, UUID.randomUUID().toString()),
        sakId = SakId(1),
        behandlingId = behandlingId,
        mottattTidspunkt = mottatt.atStartOfDay(),
        type = InnsendingType.SØKNAD,
        kanal = Kanal.DIGITAL,
        strukturertDokument = null,
    )
}
