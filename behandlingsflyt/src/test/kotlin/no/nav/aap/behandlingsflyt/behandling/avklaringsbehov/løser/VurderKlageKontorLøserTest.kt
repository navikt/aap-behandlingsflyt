package no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løser

import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løsning.VurderKlageKontorLøsning
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.Hjemmel
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.klagebehandling.KlageInnstilling
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.klagebehandling.kontor.KlagevurderingKontorLøsningDto
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.påklagetbehandling.PåklagetBehandlingVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.påklagetbehandling.PåklagetVedtakType
import no.nav.aap.behandlingsflyt.help.avklaringsbehovKontekst
import no.nav.aap.behandlingsflyt.help.opprettInMemorySakOgKlage
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.Behandling
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryKlagebehandlingKontorRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryPåklagetBehandlingRepository
import no.nav.aap.komponenter.httpklient.exception.UgyldigForespørselException
import no.nav.aap.komponenter.verdityper.Bruker
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import java.time.Instant
import java.util.UUID

class VurderKlageKontorLøserTest {
    private val klagebehandlingKontorRepository = InMemoryKlagebehandlingKontorRepository
    private val påklagetBehandlingRepository = InMemoryPåklagetBehandlingRepository

    @Test
    fun `løs skal returnere et løsningsresultat når vilkårSomOmgjøres inneholder gyldige hjemler`() {
        val klage = klageMedVurdering(type = PåklagetVedtakType.KELVIN_BEHANDLING)

        val vurderKlageKontorLøser = løser()
        val kontekst = avklaringsbehovKontekst { this.behandling = klage }

        val løsning = vurderKlageKontorLøser.løs(
            kontekst = kontekst, løsning = VurderKlageKontorLøsning(
                klagevurderingKontor = KlagevurderingKontorLøsningDto(
                    begrunnelse = "Begrunnelse for klage",
                    notat = "Notat",
                    innstilling = KlageInnstilling.OMGJØR,
                    vilkårSomOpprettholdes = emptyList(),
                    vilkårSomOmgjøres = listOf(Hjemmel.FOLKETRYGDLOVEN_11_5)
                )
            )
        )

        assertThat(løsning.begrunnelse).isEqualTo("Begrunnelse for klage")
    }

    @Test
    fun `løs skal kaste exception når vilkårSomOmgjøres inneholder hjemler som ikke kan mappes via tilÅrsak`() {
        val klage = klageMedVurdering(type = PåklagetVedtakType.KELVIN_BEHANDLING)

        val vurderKlageKontorLøser = løser()

        val løsning = VurderKlageKontorLøsning(
            klagevurderingKontor = KlagevurderingKontorLøsningDto(
                begrunnelse = "Begrunnelse for klage",
                notat = "Notat",
                innstilling = KlageInnstilling.OMGJØR,
                vilkårSomOpprettholdes = emptyList(),
                vilkårSomOmgjøres = listOf(Hjemmel.FOLKETRYGDLOVEN_11_31)
            )
        )

        val exception = assertThrows<UgyldigForespørselException> {
            vurderKlageKontorLøser.løs(
                kontekst = avklaringsbehovKontekst { this.behandling = klage }, løsning = løsning
            )
        }

        assertThat(exception.message).contains("FOLKETRYGDLOVEN_11_3")
    }

    @ParameterizedTest
    @EnumSource(
        KlageInnstilling::class,
        mode = EnumSource.Mode.INCLUDE,
        names = ["OMGJØR", "DELVIS_OMGJØR"]
    )
    fun `løs skal avvise omgjøring av tilbakekreving før vurderingen lagres`(innstilling: KlageInnstilling) {
        val klage = klageMedVurdering(type = PåklagetVedtakType.TILBAKEKREVING)
        val exception = assertThrows<UgyldigForespørselException> {
            løser().løs(
                kontekst = avklaringsbehovKontekst { this.behandling = klage },
                løsning = lagLøsning(innstilling)
            )
        }

        assertThat(exception.message)
            .isEqualTo("Omgjøring støttes ikke for tilbakekreving. Opprett manuell sak i Porten.")
        assertThat(klagebehandlingKontorRepository.hentHvisEksisterer(klage.id)).isNull()
    }

    @Test
    fun `løs skal kaste UgyldigForespørselException og ikke lagre når påklaget vedtak ikke er fastsatt`() {
        val (_, _, klage) = opprettInMemorySakOgKlage()

        val exception = assertThrows<UgyldigForespørselException> {
            løser().løs(
                kontekst = avklaringsbehovKontekst { this.behandling = klage },
                løsning = lagLøsning(KlageInnstilling.OPPRETTHOLD)
            )
        }

        assertThat(exception.message).isEqualTo("Påklaget vedtak er ikke fastsatt")
        assertThat(klagebehandlingKontorRepository.hentHvisEksisterer(klage.id)).isNull()
    }

    @Test
    fun `løs skal tillate opprettholdelse av tilbakekreving`() {
        val klage = klageMedVurdering(type = PåklagetVedtakType.TILBAKEKREVING)

        val resultat = løser().løs(
            kontekst = avklaringsbehovKontekst { this.behandling = klage },
            løsning = lagLøsning(KlageInnstilling.OPPRETTHOLD)
        )

        assertThat(resultat.begrunnelse).isEqualTo("Begrunnelse for klage")
    }

    @Test
    fun `løs skal tillate opprettholdelse av flere hjemler uten støtte for omgjøring`() {
        val klage = klageMedVurdering(type = PåklagetVedtakType.KELVIN_BEHANDLING)

        val kontekst = avklaringsbehovKontekst { this.behandling = klage }
        val hjemler = listOf(
            Hjemmel.FOLKETRYGDLOVEN_22_7,
            Hjemmel.FOLKETRYGDLOVEN_22_8,
            Hjemmel.FOLKETRYGDLOVEN_22_14_FJERDE_LEDD
        )

        løser().løs(
            kontekst = kontekst,
            løsning = lagLøsning(KlageInnstilling.OPPRETTHOLD, hjemler)
        )

        val uthentet = klagebehandlingKontorRepository.hentHvisEksisterer(klage.id)?.vurdering!!
        assertThat(uthentet.vilkårSomOpprettholdes).isEqualTo(hjemler)
        assertThat(uthentet.vilkårSomOmgjøres).isEmpty()
    }

    @ParameterizedTest
    @EnumSource(
        Hjemmel::class,
        names = ["FOLKETRYGDLOVEN_22_7", "FOLKETRYGDLOVEN_22_8", "FOLKETRYGDLOVEN_22_14_FJERDE_LEDD"]
    )
    fun `løs skal avvise hel og delvis omgjøring av nye hjemler`(hjemmel: Hjemmel) {
        val klage = klageMedVurdering(type = PåklagetVedtakType.KELVIN_BEHANDLING)

        for (innstilling in listOf(KlageInnstilling.OMGJØR, KlageInnstilling.DELVIS_OMGJØR)) {
            val exception = assertThrows<UgyldigForespørselException> {
                løser().løs(
                    kontekst = avklaringsbehovKontekst { this.behandling = klage },
                    løsning = lagLøsning(innstilling, listOf(hjemmel))
                )
            }

            assertThat(exception.message).contains(hjemmel.name)
        }
    }

    private fun løser() = VurderKlageKontorLøser(klagebehandlingKontorRepository, påklagetBehandlingRepository)

    private fun lagLøsning(
        innstilling: KlageInnstilling,
        hjemler: List<Hjemmel> = listOf(Hjemmel.FOLKETRYGDLOVEN_11_5)
    ) = VurderKlageKontorLøsning(
        klagevurderingKontor = KlagevurderingKontorLøsningDto(
            begrunnelse = "Begrunnelse for klage",
            notat = "Notat",
            innstilling = innstilling,
            vilkårSomOpprettholdes = when (innstilling) {
                KlageInnstilling.OMGJØR -> emptyList()
                KlageInnstilling.OPPRETTHOLD, KlageInnstilling.DELVIS_OMGJØR ->
                    hjemler
            },
            vilkårSomOmgjøres = when (innstilling) {
                KlageInnstilling.OPPRETTHOLD -> emptyList()
                KlageInnstilling.OMGJØR, KlageInnstilling.DELVIS_OMGJØR ->
                    hjemler
            }
        )
    )

    private fun klageMedVurdering(type: PåklagetVedtakType): Behandling {
        val (_, behandling, klage) = opprettInMemorySakOgKlage()

        påklagetBehandlingRepository.lagre(
            klage.id, PåklagetBehandlingVurdering(
                påklagetVedtakType = type,
                påklagetBehandling = if (type == PåklagetVedtakType.KELVIN_BEHANDLING) behandling.id else null,
                påklagetTilbakekrevingsbehandling = if (type == PåklagetVedtakType.TILBAKEKREVING) UUID.randomUUID() else null,
                vurdertAv = Bruker("BRUKER"),
                opprettet = Instant.now()
            )
        )

        return klage
    }

}