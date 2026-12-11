package no.nav.aap.bistandsbehov

import no.nav.aap.behandlingsflyt.arena.ArenaMigreringService
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.Avklaringsbehov
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.AvklaringsbehovService
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.VilkårService
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.ArbeidsevneNedsattValg
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.Sykdomsvurdering
import no.nav.aap.behandlingsflyt.help.opprettInMemorySakOgBehandling
import no.nav.aap.behandlingsflyt.integrasjon.createGatewayProvider
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.Behandling
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.FlytKontekstMedPerioder
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.Sak
import no.nav.aap.behandlingsflyt.test.AlleAvskruddUnleash
import no.nav.aap.behandlingsflyt.test.FakeArenaOppslagGateway
import no.nav.aap.behandlingsflyt.test.FakeTidligereVurderinger
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryAvklaringsbehovRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryBistandRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryOvergangUføreRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemorySykdomRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryVilkårsresultatRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.inMemoryRepositoryProvider
import no.nav.aap.behandlingsflyt.test.januar
import no.nav.aap.komponenter.verdityper.Bruker
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.Instant

class VurderBistandsbehovStegTest {
    private val gatewayProvider = createGatewayProvider {
        register<AlleAvskruddUnleash>()
        register<FakeArenaOppslagGateway>()
    }

    @Test
    fun `Gjeldende vurdering er ikke god nok dersom den ikke dekker hele rettighetsperioden`() {
        val søknadsdato = 1 januar 2020
        val (sak, behandling) = opprettInMemorySakOgBehandling(søknadsdato = søknadsdato)
//        val sak = opprettInMemorySak(søknadsdato)
//        val behandling = behandling(sak, typeBehandling = TypeBehandling.Førstegangsbehandling)

        InMemoryBistandRepository.lagre(
            behandling.id, listOf(
                Bistandsvurdering(
                    vurdertIBehandling = BehandlingId(1),
                    begrunnelse = "Begrunnelse",
                    erBehovForAktivBehandling = true,
                    erBehovForArbeidsrettetTiltak = true,
                    erBehovForAnnenOppfølging = false,
                    fom = søknadsdato.plusDays(10),
                    vurdertAv = Bruker("Z00000"),
                    skalVurdereAapIOvergangTilArbeid = null,
                    overgangBegrunnelse = null,
                    opprettet = Instant.now(),
                    tom = null
                )
            )
        )

        val kontekstMedPerioder = flytKontekstMedPerioder(sak, behandling)

        InMemorySykdomRepository.lagre(
            behandling.id, listOf(
                Sykdomsvurdering(
                    begrunnelse = "",
                    harSkadeSykdomEllerLyte = true,
                    erSkadeSykdomEllerLyteVesentligdel = true,
                    erNedsettelseIArbeidsevneMerEnnHalvparten = true,
                    erNedsettelseIArbeidsevneMerEnnYrkesskadeGrense = null,
                    harNedsattArbeidsevne = ArbeidsevneNedsattValg.JA,
                    yrkesskadeBegrunnelse = null,
                    vurderingenGjelderFra = søknadsdato,
                    vurderingenGjelderTil = null,
                    vurdertAv = Bruker("Z00000"),
                    opprettet = Instant.now(),
                    vurdertIBehandling = behandling.id,
                    diagnose = null
                )
            )
        )

        val steg = VurderBistandsbehovSteg(
            unleashGateway = AlleAvskruddUnleash,
            bistandRepository = InMemoryBistandRepository,
            sykdomsRepository = InMemorySykdomRepository,
            vilkårService = VilkårService(InMemoryVilkårsresultatRepository),
            overgangUføreRepository = InMemoryOvergangUføreRepository,
            tidligereVurderinger = FakeTidligereVurderinger(),
            avklaringsbehovService = AvklaringsbehovService(inMemoryRepositoryProvider, gatewayProvider),
            arenaMigreringService = ArenaMigreringService(inMemoryRepositoryProvider, gatewayProvider),
        )

        opprettOgLøsBistandsbehov(behandling)
        var behov = hentBistandsbehov(behandling)
        assertThat(behov!!.erÅpent()).isFalse
        steg.utfør(kontekstMedPerioder)
        behov = hentBistandsbehov(behandling)
        assertThat(behov!!.erÅpent()).isTrue
    }

    private fun opprettOgLøsBistandsbehov(behandling: Behandling) {
        InMemoryAvklaringsbehovRepository.opprett(
            behandling.id,
            Definisjon.AVKLAR_BISTANDSBEHOV,
            Definisjon.AVKLAR_BISTANDSBEHOV.løsesISteg,
            null,
            "..."
        )
        InMemoryAvklaringsbehovRepository.hentAvklaringsbehovene(behandling.id)
            .løsAvklaringsbehov(Definisjon.AVKLAR_BISTANDSBEHOV, "...", Bruker("meg"))
    }

    private fun hentBistandsbehov(behandling: Behandling): Avklaringsbehov? =
        InMemoryAvklaringsbehovRepository.hentAvklaringsbehovene(behandling.id)
            .hentBehovForDefinisjon(Definisjon.AVKLAR_BISTANDSBEHOV)


    private fun flytKontekstMedPerioder(
        sak: Sak,
        behandling: Behandling
    ): FlytKontekstMedPerioder = no.nav.aap.behandlingsflyt.help.flytKontekstMedPerioder {
        this.behandling = behandling
        this.rettighetsperiode = sak.rettighetsperiode
    }

}