package no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løser

import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løser.vedtak.TotrinnsVurdering
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løser.vedtak.ÅrsakTilReturKode
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.ÅrsakTilRetur
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Status
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løsning.FatteVedtakLøsning
import no.nav.aap.behandlingsflyt.help.avklaringsbehovKontekst
import no.nav.aap.behandlingsflyt.help.opprettInMemorySak
import no.nav.aap.behandlingsflyt.integrasjon.createGatewayProvider
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.AvklaringsbehovKode
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.kontrakt.behandling.TypeBehandling
import no.nav.aap.behandlingsflyt.kontrakt.steg.StegType
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.Behandling
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.VurderingsbehovMedPeriode
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.VurderingsbehovOgÅrsak
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.ÅrsakTilOpprettelse
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.Vurderingsbehov
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.Sak
import no.nav.aap.behandlingsflyt.test.AlleAvskruddUnleash
import no.nav.aap.behandlingsflyt.test.MockDataSource
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryAvklaringsbehovRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryBehandlingRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemorySakRepository
import no.nav.aap.komponenter.dbconnect.transaction
import no.nav.aap.komponenter.httpklient.exception.UgyldigForespørselException
import no.nav.aap.komponenter.repository.RepositoryRegistry
import no.nav.aap.komponenter.verdityper.Bruker
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class FatteVedtakLøserTest {
    private val repositoryRegistry = RepositoryRegistry()
        .register(InMemorySakRepository::class)
        .register(InMemoryAvklaringsbehovRepository::class)
        .register(InMemoryBehandlingRepository::class)

    @Test
    fun `Skal ikke reåpne behov før det som det returneres til`() {

        val (_, behandling) = opprettPersonBehandlingOgSak()
        val avklaringsbehovRepository = InMemoryAvklaringsbehovRepository

        // Oppretter avklaringsbehov på soning
        avklaringsbehovRepository.opprett(
            behandling.id, definisjon = Definisjon.AVKLAR_SONINGSFORRHOLD,
            funnetISteg = StegType.DU_ER_ET_ANNET_STED,
            frist = null,
            begrunnelse = "ddd",
            grunn = null,
            endretAv = Bruker("Fredrik")
        )

        // Oppretter og løser et avklaringsbehov på sykdom
        avklaringsbehovRepository.opprett(
            behandling.id, definisjon = Definisjon.AVKLAR_SYKDOM,
            funnetISteg = StegType.AVKLAR_SYKDOM,
            frist = null,
            begrunnelse = "ddd",
            grunn = null,
            endretAv = Bruker("Fredrik")
        )
        avklaringsbehovRepository.hentAvklaringsbehovene(behandling.id).løsAvklaringsbehov(
            definisjon = Definisjon.AVKLAR_SYKDOM,
            begrunnelse = "...",
            endretAv = Bruker("xxx"),
        )

        val fatteVedtakLøser = MockDataSource().transaction {
            FatteVedtakLøser(repositoryRegistry.provider(it), createGatewayProvider {register<AlleAvskruddUnleash>() })
        }

        // Totrinnsvurdering ikke godkjent.
        fatteVedtakLøser.løs(
            avklaringsbehovKontekst { this.behandling = behandling },
            løsning = FatteVedtakLøsning(
                vurderinger = listOf(
                    TotrinnsVurdering(
                        definisjon = AvklaringsbehovKode.`5010`,
                        godkjent = false,
                        begrunnelse = "nei",
                        grunner = null,
                    )
                ),
                behovstype = AvklaringsbehovKode.`5010`
            )
        )

        // Kun avklar soningsbehov er gjenåpnet
        assertThat(avklaringsbehovRepository.hentAvklaringsbehovene(behandling.id).alle()).hasSize(2)
        assertThat(avklaringsbehovRepository.hentAvklaringsbehovene(behandling.id).måLøses()).hasSize(1)
        assertThat(avklaringsbehovRepository.hentAvklaringsbehovene(behandling.id).måLøses().first().definisjon).isEqualTo(
            Definisjon.AVKLAR_SONINGSFORRHOLD
        )
    }

    @Test
    fun `Skal beholde godkjenninger når beslutter samtidig returnerer en annen vurdering`() {
        val (_, behandling) = opprettPersonBehandlingOgSak()
        val repository = InMemoryAvklaringsbehovRepository
        val godkjenteBehov = listOf(
            Definisjon.AVKLAR_SYKDOM,
            Definisjon.AVKLAR_BISTANDSBEHOV,
            Definisjon.FASTSETT_BEREGNINGSTIDSPUNKT
        )
        val returnertBehov = Definisjon.AVKLAR_FORUTGÅENDE_MEDLEMSKAP
        val alleBehov = godkjenteBehov + returnertBehov
        val løser = opprettLøser()

        alleBehov.forEach { opprettOgLøs(behandling, it) }

        // Første runde: de tre underkjennes og løses på nytt
        løser.løs(
            avklaringsbehovKontekst { this.behandling = behandling },
            FatteVedtakLøsning(
                vurderinger = godkjenteBehov.map { vurdering(it, godkjent = false) } + vurdering(returnertBehov, true),
                behovstype = AvklaringsbehovKode.`5099`
            )
        )
        godkjenteBehov.forEach { opprettOgLøs(behandling, it) }

        // Andre runde: de tre godkjennes, det siste underkjennes
        løser.løs(
            avklaringsbehovKontekst { this.behandling = behandling },
            FatteVedtakLøsning(
                vurderinger = godkjenteBehov.map { vurdering(it, godkjent = true) } +
                        vurdering(returnertBehov, godkjent = false),
                behovstype = AvklaringsbehovKode.`5099`
            )
        )

        val avklaringsbehovene = repository.hentAvklaringsbehovene(behandling.id)
        godkjenteBehov.forEach {
            assertThat(avklaringsbehovene.hentBehovForDefinisjon(it)!!.erTotrinnsVurdert()).isTrue()
        }
        val returnert = avklaringsbehovene.hentBehovForDefinisjon(returnertBehov)!!
        assertThat(returnert.status()).isEqualTo(Status.SENDT_TILBAKE_FRA_BESLUTTER)
        assertThat(returnert.årsakTilRetur().single().årsak).isEqualTo(ÅrsakTilReturKode.MANGELFULL_BEGRUNNELSE)
        assertThat(avklaringsbehovene.måLøses().map { it.definisjon }).containsExactly(returnertBehov)

        // Endrer saksbehandler en godkjent vurdering, må beslutter vurdere den på nytt
        avklaringsbehovene.løsAvklaringsbehov(Definisjon.AVKLAR_SYKDOM, "endret", Bruker("saksbehandler"))
        val endret = repository.hentAvklaringsbehovene(behandling.id).hentBehovForDefinisjon(Definisjon.AVKLAR_SYKDOM)!!
        assertThat(endret.erTotrinnsVurdert()).isFalse()
        assertThat(endret.status()).isEqualTo(Status.AVSLUTTET)
    }

    @Test
    fun `Skal tillate delvis innsending når minst én vurdering sendes tilbake`() {
        val (_, behandling) = opprettPersonBehandlingOgSak()
        val repository = InMemoryAvklaringsbehovRepository
        listOf(Definisjon.AVKLAR_SYKDOM, Definisjon.AVKLAR_BISTANDSBEHOV, Definisjon.AVKLAR_FORUTGÅENDE_MEDLEMSKAP)
            .forEach { opprettOgLøs(behandling, it) }

        opprettLøser().løs(
            avklaringsbehovKontekst { this.behandling = behandling },
            FatteVedtakLøsning(
                vurderinger = listOf(
                    vurdering(Definisjon.AVKLAR_SYKDOM, godkjent = true),
                    utenVurdering(Definisjon.AVKLAR_BISTANDSBEHOV),
                    vurdering(Definisjon.AVKLAR_FORUTGÅENDE_MEDLEMSKAP, godkjent = false)
                ),
                behovstype = AvklaringsbehovKode.`5099`
            )
        )

        val avklaringsbehovene = repository.hentAvklaringsbehovene(behandling.id)
        assertThat(avklaringsbehovene.hentBehovForDefinisjon(Definisjon.AVKLAR_SYKDOM)!!.erTotrinnsVurdert()).isTrue()
        assertThat(avklaringsbehovene.hentBehovForDefinisjon(Definisjon.AVKLAR_BISTANDSBEHOV)!!.status())
            .isEqualTo(Status.AVSLUTTET)
        assertThat(avklaringsbehovene.hentBehovForDefinisjon(Definisjon.AVKLAR_FORUTGÅENDE_MEDLEMSKAP)!!.status())
            .isEqualTo(Status.SENDT_TILBAKE_FRA_BESLUTTER)
    }

    @Test
    fun `Skal avvise delvis innsending når ingen vurderinger sendes tilbake`() {
        val (_, behandling) = opprettPersonBehandlingOgSak()
        val repository = InMemoryAvklaringsbehovRepository
        listOf(Definisjon.AVKLAR_SYKDOM, Definisjon.AVKLAR_BISTANDSBEHOV).forEach { opprettOgLøs(behandling, it) }

        assertThrows<UgyldigForespørselException> {
            opprettLøser().løs(
                avklaringsbehovKontekst { this.behandling = behandling },
                FatteVedtakLøsning(
                    vurderinger = listOf(
                        vurdering(Definisjon.AVKLAR_SYKDOM, godkjent = true),
                        utenVurdering(Definisjon.AVKLAR_BISTANDSBEHOV)
                    ),
                    behovstype = AvklaringsbehovKode.`5099`
                )
            )
        }

        val avklaringsbehovene = repository.hentAvklaringsbehovene(behandling.id)
        assertThat(avklaringsbehovene.hentBehovForDefinisjon(Definisjon.AVKLAR_SYKDOM)!!.status())
            .isEqualTo(Status.AVSLUTTET)
    }

    private fun utenVurdering(definisjon: Definisjon) = TotrinnsVurdering(
        definisjon = definisjon.kode,
        godkjent = null,
        begrunnelse = null,
        grunner = null
    )

    private fun vurdering(definisjon: Definisjon, godkjent: Boolean) = TotrinnsVurdering(
        definisjon = definisjon.kode,
        godkjent = godkjent,
        begrunnelse = if (godkjent) null else "mangler",
        grunner = if (godkjent) null else listOf(ÅrsakTilRetur(ÅrsakTilReturKode.MANGELFULL_BEGRUNNELSE, null)),
    )

    private fun opprettLøser(): FatteVedtakLøser = MockDataSource().transaction {
        FatteVedtakLøser(repositoryRegistry.provider(it), createGatewayProvider { register<AlleAvskruddUnleash>() })
    }

    private fun opprettOgLøs(behandling: Behandling, definisjon: Definisjon) {
        val repository = InMemoryAvklaringsbehovRepository
        if (repository.hentAvklaringsbehovene(behandling.id).hentBehovForDefinisjon(definisjon) == null) {
            repository.opprett(
                behandling.id, definisjon = definisjon,
                funnetISteg = definisjon.løsesISteg,
                frist = null,
                begrunnelse = "ddd",
                grunn = null,
                endretAv = Bruker("Fredrik")
            )
        }
        repository.hentAvklaringsbehovene(behandling.id)
            .løsAvklaringsbehov(definisjon, "løst", Bruker("saksbehandler"))
    }

    private fun opprettPersonBehandlingOgSak(): Pair<Sak, Behandling> {
        val sak = opprettInMemorySak()
        val behandling = InMemoryBehandlingRepository.opprettBehandling(
            sakId = sak.id,
            typeBehandling = TypeBehandling.Førstegangsbehandling,
            forrigeBehandlingId = null,
            vurderingsbehovOgÅrsak = VurderingsbehovOgÅrsak(
                vurderingsbehov = listOf(VurderingsbehovMedPeriode(Vurderingsbehov.MOTTATT_SØKNAD)),
                årsak = ÅrsakTilOpprettelse.SØKNAD
            ),
        )
        return Pair(sak, behandling)
    }
}