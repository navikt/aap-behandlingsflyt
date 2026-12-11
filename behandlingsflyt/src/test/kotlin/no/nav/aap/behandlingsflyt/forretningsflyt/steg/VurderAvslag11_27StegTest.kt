package no.nav.aap.behandlingsflyt.forretningsflyt.steg

import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.AvklaringsbehovService
import no.nav.aap.behandlingsflyt.behandling.avslag11_27.Avslag11_27Vurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Kravreferanse
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.RelevantSøknadKrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Søknadsdato
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.SøknadsdatoÅrsak
import no.nav.aap.behandlingsflyt.help.flytKontekstMedPerioder
import no.nav.aap.behandlingsflyt.help.opprettInMemorySakOgBehandling
import no.nav.aap.behandlingsflyt.integrasjon.createGatewayProvider
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.Vurderingsbehov
import no.nav.aap.behandlingsflyt.test.AlleAvskruddUnleash
import no.nav.aap.behandlingsflyt.test.FakeTidligereVurderinger
import no.nav.aap.behandlingsflyt.test.FakeUnleashBaseWithDefaultDisabled
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryAvklaringsbehovRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryAvslag11_27Repository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryKravRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.inMemoryRepositoryProvider
import no.nav.aap.behandlingsflyt.test.februar
import no.nav.aap.behandlingsflyt.test.januar
import no.nav.aap.behandlingsflyt.unleash.BehandlingsflytFeature
import no.nav.aap.komponenter.verdityper.Bruker
import no.nav.aap.verdityper.dokument.JournalpostId
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.Instant

class VurderAvslag11_27StegTest {
    @Test
    fun `toggle av og ingen manuelt vurderingsbehov oppretter ikke avklaringsbehov`() {
        val (_, behandling) = opprettInMemorySakOgBehandling(1 januar 2026)
        val tidligereVurderinger = FakeTidligereVurderinger()
        val steg = steg(manuellVurdering = false, tidligereVurderinger = tidligereVurderinger)

        steg.utfør(flytKontekstMedPerioder { this.behandling = behandling })

        assertThat(
            InMemoryAvklaringsbehovRepository.hentAvklaringsbehovene(behandling.id)
                .hentBehovForDefinisjon(Definisjon.VURDER_AVSLAG_11_27)
        ).isNull()
    }

    @Test
    fun `toggle på løfter behov for to ikke avslåtte krav selv om det ikke er mulig med rett til AAP`() {
        val (_, behandling) = opprettInMemorySakOgBehandling(1 januar 2026)
        lagreKrav(behandling.id, antall = 2)
        val tidligereVurderinger = FakeTidligereVurderinger().apply {
            avslagEllerIngenBehandlingsgrunnlag = true
        }
        val steg = steg(manuellVurdering = true, tidligereVurderinger = tidligereVurderinger)

        steg.utfør(
            flytKontekstMedPerioder {
                this.behandling = behandling
                this.vurderingsbehovRelevanteForSteg = setOf(Vurderingsbehov.VURDER_AVSLAG_11_27)
            }
        )

        assertThat(InMemoryAvklaringsbehovRepository.hentAvklaringsbehovene(behandling.id)
            .hentBehovForDefinisjon(Definisjon.VURDER_AVSLAG_11_27)).isNotNull
    }

    @Test
    fun `behov blir tilstrekkelig vurdert når eldste krav er avslått i behandlingen`() {
        val (_, behandling) = opprettInMemorySakOgBehandling(1 januar 2026)
        val krav = lagreKrav(behandling.id, antall = 2)
        val tidligereVurderinger = FakeTidligereVurderinger().apply {
            avslagEllerIngenBehandlingsgrunnlag = true
        }
        val steg = steg(manuellVurdering = true, tidligereVurderinger = tidligereVurderinger)
        val kontekst = flytKontekstMedPerioder {
            this.behandling = behandling
            this.vurderingsbehovRelevanteForSteg = setOf(Vurderingsbehov.VURDER_AVSLAG_11_27)
        }

        steg.utfør(kontekst)
        val avklaringsbehov = InMemoryAvklaringsbehovRepository.hentAvklaringsbehovene(behandling.id)
        avklaringsbehov.løsAvklaringsbehov(
            Definisjon.VURDER_AVSLAG_11_27,
            "Vurdert",
            Bruker("Z123456"),
        )
        steg.utfør(kontekst)
        assertThat(avklaringsbehov.hentBehovForDefinisjon(Definisjon.VURDER_AVSLAG_11_27)!!.erÅpent()).isTrue()

        lagreAvslag(behandling.id, krav)
        steg.utfør(kontekst)

        assertThat(avklaringsbehov.hentBehovForDefinisjon(Definisjon.VURDER_AVSLAG_11_27)!!.erÅpent()).isFalse()
    }

    @Test
    fun `ett krav oppretter ikke nytt behov`() {
        val (_, behandling) = opprettInMemorySakOgBehandling(1 januar 2026)
        lagreKrav(behandling.id, antall = 1)
        val steg = steg(manuellVurdering = true, tidligereVurderinger = FakeTidligereVurderinger())

        steg.utfør(
            flytKontekstMedPerioder { this.behandling = behandling }
        )

        assertThat(InMemoryAvklaringsbehovRepository.hentAvklaringsbehovene(behandling.id)
            .hentBehovForDefinisjon(Definisjon.VURDER_AVSLAG_11_27)).isNull()
    }

    @Test
    fun `avslag på krav som er erstattet stopper i steget til det nye kravet er vurdert`() {
        val (_, behandling) = opprettInMemorySakOgBehandling(1 januar 2026)
        val erstattetKrav = lagreKrav(behandling.id, antall = 1).single()
        val steg = steg(manuellVurdering = true, tidligereVurderinger = FakeTidligereVurderinger())
        val kontekst = flytKontekstMedPerioder {
            this.behandling = behandling
            this.vurderingsbehovRelevanteForSteg = setOf(Vurderingsbehov.VURDER_AVSLAG_11_27)
        }
        steg.utfør(kontekst)
        val avklaringsbehov = InMemoryAvklaringsbehovRepository.hentAvklaringsbehovene(behandling.id)
        lagreAvslag(behandling.id, listOf(erstattetKrav))
        avklaringsbehov.løsAvklaringsbehov(Definisjon.VURDER_AVSLAG_11_27, "Vurdert", Bruker("Z123456"))
        steg.utfør(kontekst)
        assertThat(avklaringsbehov.hentBehovForDefinisjon(Definisjon.VURDER_AVSLAG_11_27)!!.erÅpent()).isFalse()

        // Kravsteget erstatter kravet med en tidligere søknad, men avslaget på det gamle kravet ligger igjen.
        val nyttKrav = lagreKrav(behandling.id, antall = 1).single()
        steg.utfør(kontekst)

        assertThat(avklaringsbehov.hentBehovForDefinisjon(Definisjon.VURDER_AVSLAG_11_27)!!.erÅpent()).isTrue()

        // Løseren erstatter avslagene i behandlingen, så det foreldreløse avslaget forsvinner. Steget slipper
        // behandlingen videre og stopper ikke på nytt.
        lagreAvslag(behandling.id, listOf(nyttKrav))
        avklaringsbehov.løsAvklaringsbehov(Definisjon.VURDER_AVSLAG_11_27, "Vurdert", Bruker("Z123456"))
        steg.utfør(kontekst)
        steg.utfør(kontekst)

        assertThat(avklaringsbehov.hentBehovForDefinisjon(Definisjon.VURDER_AVSLAG_11_27)!!.erÅpent()).isFalse()
    }

    private fun steg(manuellVurdering: Boolean, tidligereVurderinger: FakeTidligereVurderinger) = VurderAvslag11_27Steg(
        avslag11_27repository = InMemoryAvslag11_27Repository,
        kravRepository = InMemoryKravRepository,
        avklaringsbehovService = AvklaringsbehovService(
            inMemoryRepositoryProvider,
            createGatewayProvider { register<AlleAvskruddUnleash>() },
        ),
        tidligereVurderinger = tidligereVurderinger,
        unleashGateway = unleash(manuellVurdering),
    )

    private fun unleash(manuellVurdering: Boolean) = FakeUnleashBaseWithDefaultDisabled(
        if (manuellVurdering) listOf(BehandlingsflytFeature.KravManuellVurdering) else emptyList()
    )

    private fun lagreKrav(behandlingId: BehandlingId, antall: Int): List<RelevantSøknadKrav> {
        val krav = (1..antall).map { indeks ->
            val søknadsdato = if (indeks == 1) 10 januar 2026 else 10 februar 2026
            RelevantSøknadKrav(
                referanse = Kravreferanse.ny(),
                journalpostId = JournalpostId("KRAV-$indeks"),
                vurdertAv = Bruker("Z123456"),
                begrunnelse = "Krav $indeks",
                vurdertIBehandling = behandlingId,
                opprettet = Instant.parse("2026-01-01T00:00:00Z"),
                søknadsdato = Søknadsdato(søknadsdato, SøknadsdatoÅrsak.SøknadMottatt, "Test"),
                overstyrMuligRettFra = null,
                muligRettFra = søknadsdato,
            )
        }
        InMemoryKravRepository.lagre(behandlingId, krav.toSet())
        return krav
    }

    private fun lagreAvslag(behandlingId: BehandlingId, krav: List<RelevantSøknadKrav>) {
        InMemoryAvslag11_27Repository.lagre(
            behandlingId,
            krav.mapIndexed { indeks, relevantKrav ->
                Avslag11_27Vurdering(
                    referanse = relevantKrav.referanse,
                    vurdertIBehandling = behandlingId,
                    opprettet = Instant.parse("2026-01-02T00:00:00Z"),
                    vurdertAv = Bruker("Z123456"),
                    begrunnelse = "Vurdert",
                    harAnnenFullYtelse = false,
                    skalAvslås1127 = indeks == 0,
                )
            }.toSet(),
        )
    }
}
