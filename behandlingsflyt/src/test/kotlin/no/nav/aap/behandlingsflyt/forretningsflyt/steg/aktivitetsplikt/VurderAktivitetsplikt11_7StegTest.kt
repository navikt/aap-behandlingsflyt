package no.nav.aap.behandlingsflyt.forretningsflyt.steg.aktivitetsplikt

import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.AvklaringsbehovKontekst
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løser.ÅrsakTilSettPåVent
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løsning.SkrivBrevAvklaringsbehovLøsning
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løsning.SkrivForhåndsvarselBruddAktivitetspliktBrevLøsning
import no.nav.aap.behandlingsflyt.behandling.brev.bestilling.BrevbestillingReferanse
import no.nav.aap.behandlingsflyt.behandling.brev.bestilling.Status
import no.nav.aap.behandlingsflyt.behandling.brev.bestilling.TypeBrev
import no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt.Aktivitetsplikt11_7Vurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt.Utfall
import no.nav.aap.behandlingsflyt.flyt.steg.FantVentebehov
import no.nav.aap.behandlingsflyt.flyt.steg.Fullført
import no.nav.aap.behandlingsflyt.flyt.steg.Ventebehov
import no.nav.aap.behandlingsflyt.flyt.testutil.FakeBrevbestillingGateway
import no.nav.aap.behandlingsflyt.help.flytKontekstMedPerioder
import no.nav.aap.behandlingsflyt.help.opprettInMemorySakOgBehandling
import no.nav.aap.behandlingsflyt.integrasjon.createGatewayProvider
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.kontrakt.behandling.Status as Behandlingsstatus
import no.nav.aap.behandlingsflyt.kontrakt.behandling.TypeBehandling
import no.nav.aap.behandlingsflyt.kontrakt.steg.StegType
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.Behandling
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.VurderingsbehovMedPeriode
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.VurderingsbehovOgÅrsak
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.ÅrsakTilOpprettelse
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.FlytKontekstMedPerioder
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.Vurderingsbehov
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.Sak
import no.nav.aap.behandlingsflyt.test.AlleAvskruddUnleash
import no.nav.aap.behandlingsflyt.test.FakeOppgavestyringGateway
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryAktivitetsplikt11_7Repository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryAvklaringsbehovRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryBehandlingRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryBrevbestillingRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.inMemoryRepositoryProvider
import no.nav.aap.komponenter.verdityper.Bruker
import no.nav.aap.komponenter.httpklient.exception.UgyldigForespørselException
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate
import java.util.*

@Suppress("ClassName")
class VurderAktivitetsplikt11_7StegTest {

    private lateinit var sak: Sak
    private lateinit var behandling: Behandling
    private lateinit var kontekst: FlytKontekstMedPerioder

    @BeforeEach
    fun setUp() {
        val (sak, behandling) = opprettInMemorySakOgBehandling()
        this.sak = sak
        this.behandling = behandling

        kontekst = flytKontekstMedPerioder {
            this.behandling = this@VurderAktivitetsplikt11_7StegTest.behandling
            this.vurderingsbehovRelevanteForSteg = setOf(Vurderingsbehov.AKTIVITETSPLIKT_11_7)
            this.rettighetsperiode  = sak.rettighetsperiode
        }
    }

    @Test
    fun `skal gi avklaringsbehov VURDER_AKTIVITETSPLIKT dersom dette ikke er håndtert aktivitetsplikt`() {
        val steg = opprettVurderAktivitetsplikt11_7Steg()

        steg.utfør(kontekst)
        val avklaringsbehovene = InMemoryAvklaringsbehovRepository.hentAvklaringsbehovene(kontekst.behandlingId)
        assertThat(avklaringsbehovene.måLøses()).hasSize(1)
        assertThat(avklaringsbehovene.måLøses().first().definisjon).isEqualTo(Definisjon.VURDER_BRUDD_11_7)
    }

    @Test
    fun `skal gi fullført dersom aktivitetsplikten er oppfylt`() {
        val steg = opprettVurderAktivitetsplikt11_7Steg()
        steg.utfør(kontekst) // Opprette avklaringsbehovene
        InMemoryAktivitetsplikt11_7Repository.lagre(
            kontekst.behandlingId, listOf(
                Aktivitetsplikt11_7Vurdering(
                    begrunnelse = "Ok",
                    erOppfylt = true,
                    utfall = null,
                    vurdertAv = Bruker("A987652"),
                    fom = kontekst.rettighetsperiode.fom.plusDays(10),
                    opprettet = Instant.now(),
                    vurdertIBehandling = kontekst.behandlingId,
                    skalIgnorereVarselFrist = false
                )
            )
        )
        val avklaringsbehov = InMemoryAvklaringsbehovRepository.hentAvklaringsbehovene(kontekst.behandlingId)
        avklaringsbehov.løsAvklaringsbehov(
            definisjon = Definisjon.VURDER_BRUDD_11_7,
            begrunnelse = "Vurdert ok",
            endretAv = Bruker("Ident")
        )

        steg.utfør(kontekst)
        val oppdatertAvklaringsbehov = InMemoryAvklaringsbehovRepository.hentAvklaringsbehovene(kontekst.behandlingId)

        assertThat(oppdatertAvklaringsbehov.måLøses()).hasSize(0)
        assertThat(oppdatertAvklaringsbehov.alle()).hasSize(1)
    }

    @Test
    fun `skal vente på forhåndsvarsel dersom aktivitetsplikten ikke er oppfylt`() {
        val steg = opprettVurderAktivitetsplikt11_7Steg()
        steg.utfør(kontekst)
        opprettAktivitetspliktIkkeOppfyltVurdering()

        steg.utfør(kontekst)
        val avklaringsbehovene = InMemoryAvklaringsbehovRepository.hentAvklaringsbehovene(kontekst.behandlingId)
        assertThat(avklaringsbehovene.måLøses()).hasSize(1)
        assertThat(avklaringsbehovene.måLøses().first().definisjon).isEqualTo(Definisjon.SKRIV_FORHÅNDSVARSEL_BRUDD_AKTIVITETSPLIKT_BREV)

        ferdigstillSkrivForhåndsvarsel()

        val resultat = steg.utfør(kontekst)
        assertThat(resultat).isInstanceOf(FantVentebehov::class.java)
    }

    @Test
    fun `skal hoppe over venting på forhåndsvarsel dersom aktivitetsplikten ikke er oppfylt men venting overstyrt av saksbehandler`() {
        val steg = opprettVurderAktivitetsplikt11_7Steg()
        steg.utfør(kontekst)
        opprettAktivitetspliktIkkeOppfyltVurdering()

        var resultat = steg.utfør(kontekst)
        assertThat(resultat).isEqualTo(Fullført)

        ferdigstillSkrivForhåndsvarsel()

        resultat = steg.utfør(kontekst)
        assertThat(resultat).isInstanceOf(FantVentebehov::class.java)

        val eksisterendeVurdering =
            InMemoryAktivitetsplikt11_7Repository.hentHvisEksisterer(kontekst.behandlingId)?.vurderinger?.find { it.vurdertIBehandling == kontekst.behandlingId }
                ?: error("Mangler vurdering for behandlingen")
        val oppdatertVurderingIgnorererFrist = eksisterendeVurdering.copy(skalIgnorereVarselFrist = true)
        InMemoryAktivitetsplikt11_7Repository.lagre(kontekst.behandlingId, listOf(oppdatertVurderingIgnorererFrist))
        resultat = steg.utfør(kontekst)
        assertThat(resultat).isEqualTo(Fullført)

        val avklaringsbehov = InMemoryAvklaringsbehovRepository.hentAvklaringsbehovene(kontekst.behandlingId)
        assertThat(avklaringsbehov.måLøses()).hasSize(0)

    }

    @Test
    fun `skal hoppe over venting på forhåndsvarsel dersom aktivitetsplikten ikke er oppfylt men fristen er passert`() {
        val steg = opprettVurderAktivitetsplikt11_7Steg()
        steg.utfør(kontekst)
        opprettAktivitetspliktIkkeOppfyltVurdering()

        steg.utfør(kontekst)
        val avklaringsbehov = InMemoryAvklaringsbehovRepository.hentAvklaringsbehovene(kontekst.behandlingId)
        assertThat(avklaringsbehov.måLøses()).hasSize(1)
        assertThat(avklaringsbehov.måLøses().first().definisjon).isEqualTo(Definisjon.SKRIV_FORHÅNDSVARSEL_BRUDD_AKTIVITETSPLIKT_BREV)

        ferdigstillSkrivForhåndsvarsel()

        var resultat = steg.utfør(kontekst)
        assertThat(resultat).isInstanceOf(FantVentebehov::class.java)
        InMemoryAktivitetsplikt11_7Repository.lagreFrist(
            kontekst.behandlingId,
            LocalDate.now(),
            LocalDate.now().minusDays(1)
        )
        resultat = steg.utfør(kontekst)
        assertThat(resultat).isEqualTo(Fullført)
    }

    @Test
    fun `skal slette forhåndsvarslet brev dersom man endrer til oppfylt`() {
        val steg = opprettVurderAktivitetsplikt11_7Steg()
        steg.utfør(kontekst)
        opprettAktivitetspliktIkkeOppfyltVurdering()

        steg.utfør(kontekst)
        var avklaringsbehovene = InMemoryAvklaringsbehovRepository.hentAvklaringsbehovene(kontekst.behandlingId)
        assertThat(avklaringsbehovene.måLøses()).hasSize(1)
        assertThat(avklaringsbehovene.måLøses().first().definisjon).isEqualTo(Definisjon.SKRIV_FORHÅNDSVARSEL_BRUDD_AKTIVITETSPLIKT_BREV)
        opprettAvklaringsbehovForÅSkriveForhåndsvarsel()

        val eksisterendeVurdering =
            InMemoryAktivitetsplikt11_7Repository.hentHvisEksisterer(kontekst.behandlingId)
                ?.vurderinger?.find { it.vurdertIBehandling == kontekst.behandlingId }
                ?: error("Mangler vurdering for behandlingen")
        val oppdatertVurderingOppfylt = eksisterendeVurdering.copy(erOppfylt = true, utfall = null)
        InMemoryAktivitetsplikt11_7Repository.lagre(kontekst.behandlingId, listOf(oppdatertVurderingOppfylt))
        steg.utfør(kontekst)
        avklaringsbehovene = InMemoryAvklaringsbehovRepository.hentAvklaringsbehovene(kontekst.behandlingId)
        assertThat(avklaringsbehovene.måLøses()).hasSize(0)

        val avklaringsbehovForhåndsvarselOppdatert = avklaringsbehovene.hentBehovForDefinisjon(Definisjon.SKRIV_FORHÅNDSVARSEL_BRUDD_AKTIVITETSPLIKT_BREV)
        assertThat(avklaringsbehovForhåndsvarselOppdatert?.status()?.erAvsluttet()).isTrue
    }


    private fun opprettAktivitetspliktIkkeOppfyltVurdering() {
        val avklaringsbehov = InMemoryAvklaringsbehovRepository.hentAvklaringsbehovene(kontekst.behandlingId)
        avklaringsbehov.løsAvklaringsbehov(
            definisjon = Definisjon.VURDER_BRUDD_11_7,
            begrunnelse = "Vurdert ok",
            endretAv = Bruker("Ident")
        )

        InMemoryAktivitetsplikt11_7Repository.lagre(
            kontekst.behandlingId, listOf(
                Aktivitetsplikt11_7Vurdering(
                    begrunnelse = "Ok",
                    erOppfylt = false,
                    utfall = Utfall.STANS,
                    vurdertAv = Bruker("A987652"),
                    fom = kontekst.rettighetsperiode.fom.plusDays(10),
                    opprettet = Instant.now(),
                    vurdertIBehandling = kontekst.behandlingId,
                    skalIgnorereVarselFrist = false
                )
            )
        )
    }

    private fun ferdigstillSkrivForhåndsvarsel() {
        opprettAvklaringsbehovForÅSkriveForhåndsvarsel()
        val avklaringsbehov = InMemoryAvklaringsbehovRepository.hentAvklaringsbehovene(kontekst.behandlingId)
        avklaringsbehov.løsAvklaringsbehov(
            definisjon = Definisjon.SKRIV_FORHÅNDSVARSEL_BRUDD_AKTIVITETSPLIKT_BREV,
            begrunnelse = "Vurdert ok",
            endretAv = Bruker("Ident")
        )
        val brevbestillingReferanse = BrevbestillingReferanse(UUID.randomUUID())
        InMemoryBrevbestillingRepository.lagre(
            behandlingId = kontekst.behandlingId,
            typeBrev = TypeBrev.FORHÅNDSVARSEL_BRUDD_AKTIVITETSPLIKT,
            bestillingReferanse = brevbestillingReferanse,
            status = Status.FULLFØRT
        )
        InMemoryAktivitetsplikt11_7Repository.lagreVarsel(kontekst.behandlingId, brevbestillingReferanse)
        InMemoryAktivitetsplikt11_7Repository.lagreFrist(
            kontekst.behandlingId,
            LocalDate.now(),
            LocalDate.now().plusDays(21)
        )
    }


    private fun opprettAvklaringsbehovForÅSkriveForhåndsvarsel() {
        InMemoryAvklaringsbehovRepository.opprett(
            kontekst.behandlingId,
            definisjon = Definisjon.SKRIV_FORHÅNDSVARSEL_BRUDD_AKTIVITETSPLIKT_BREV,
            funnetISteg = StegType.VURDER_AKTIVITETSPLIKT_11_7,
            frist = null,
            begrunnelse = "Begrunnelse",
            endretAv = Bruker("Ident"),
        )
    }

    @Test
    fun `avbryter utkastet og beholder opprinnelig frist bare for den bekreftede datorettingen`() {
        val årsak = VurderingsbehovOgÅrsak(
            listOf(VurderingsbehovMedPeriode(Vurderingsbehov.AKTIVITETSPLIKT_11_7)),
            ÅrsakTilOpprettelse.MANUELL_OPPRETTELSE
        )
        val forrige = InMemoryBehandlingRepository.opprettBehandling(sak.id, TypeBehandling.Aktivitetsplikt, null, årsak)
        InMemoryBehandlingRepository.oppdaterBehandlingStatus(forrige.id, Behandlingsstatus.AVSLUTTET)
        val ny = InMemoryBehandlingRepository.opprettBehandling(sak.id, TypeBehandling.Aktivitetsplikt, forrige.id, årsak)
        val flytkontekst = flytKontekstMedPerioder {
            behandling = ny
            vurderingsbehovRelevanteForSteg = setOf(Vurderingsbehov.AKTIVITETSPLIKT_11_7)
            rettighetsperiode = sak.rettighetsperiode
        }
        val bruker = Bruker("A987652")
        val opprinnelig = Aktivitetsplikt11_7Vurdering(
            "Brudd på aktivitetsplikten", false, Utfall.STANS, bruker, LocalDate.now().minusDays(5),
            Instant.now().minusSeconds(10), forrige.id, false
        )
        val korrigert = opprinnelig.copy(
            fom = opprinnelig.fom.plusDays(1), vurdertIBehandling = ny.id, opprettet = Instant.now()
        )
        val repo = InMemoryAktivitetsplikt11_7Repository
        repo.lagre(forrige.id, listOf(opprinnelig))
        repo.lagre(ny.id, listOf(korrigert, opprinnelig))
        val tidligereBrev = BrevbestillingReferanse(UUID.randomUUID())
        InMemoryBrevbestillingRepository.lagre(
            forrige.id, TypeBrev.FORHÅNDSVARSEL_BRUDD_AKTIVITETSPLIKT, tidligereBrev, Status.FULLFØRT
        )
        val frist = LocalDate.now().plusDays(9)
        repo.lagreVarsel(forrige.id, tidligereBrev)

        val gatewayProvider = opprettGatewayProvider()
        val steg = VurderAktivitetsplikt11_7Steg.konstruer(inMemoryRepositoryProvider, gatewayProvider)
        steg.utfør(flytkontekst)
        val avklaringsbehov = InMemoryAvklaringsbehovRepository.hentAvklaringsbehovene(ny.id)
        avklaringsbehov.løsAvklaringsbehov(Definisjon.VURDER_BRUDD_11_7, korrigert.begrunnelse, bruker)
        val utkast = InMemoryBrevbestillingRepository.hent(ny.id).single()
        val løsning = SkrivForhåndsvarselBruddAktivitetspliktBrevLøsning(
            brevbestillingReferanse = utkast.referanse.brevbestillingReferanse,
            handling = SkrivBrevAvklaringsbehovLøsning.Handling.AVBRYT,
            begrunnelse = "Varslet gjelder samme brudd og dekker den korrigerte datoen."
        )
        val løserkontekst = AvklaringsbehovKontekst(bruker, ny.flytKontekst())
        assertThatThrownBy { løsning.løs(inMemoryRepositoryProvider, løserkontekst, gatewayProvider) }
            .isInstanceOf(UgyldigForespørselException::class.java)
        assertThat(InMemoryBrevbestillingRepository.hent(ny.id).single().status).isEqualTo(Status.FORHÅNDSVISNING_KLAR)

        repo.lagreFrist(forrige.id, LocalDate.now().minusDays(12), frist)
        val resultat = løsning.løs(inMemoryRepositoryProvider, løserkontekst, gatewayProvider)
        avklaringsbehov.løsAvklaringsbehov(
            Definisjon.SKRIV_FORHÅNDSVARSEL_BRUDD_AKTIVITETSPLIKT_BREV, resultat.begrunnelse, bruker
        )
        val ventebehov = FantVentebehov(
            Ventebehov(
                Definisjon.VENTE_PÅ_FRIST_FORHÅNDSVARSEL_BRUDD_AKTIVITETSPLIKT,
                ÅrsakTilSettPåVent.VENTER_PÅ_SVAR_FRA_BRUKER,
                frist
            )
        )
        repeat(2) {
            assertThat(steg.utfør(flytkontekst)).isEqualTo(ventebehov)
            assertThat(InMemoryBrevbestillingRepository.hent(ny.id).single().status).isEqualTo(Status.AVBRUTT)
        }

        avklaringsbehov.leggTil(
            definisjon = Definisjon.VENTE_PÅ_FRIST_FORHÅNDSVARSEL_BRUDD_AKTIVITETSPLIKT,
            funnetISteg = StegType.VURDER_AKTIVITETSPLIKT_11_7,
            perioderSomIkkeErTilstrekkeligVurdert = null,
            perioderVedtaketBehøverVurdering = null,
            perioderVilkåretErRelevant = null,
            frist = frist,
            grunn = ÅrsakTilSettPåVent.VENTER_PÅ_SVAR_FRA_BRUKER
        )
        val nyVurdering = korrigert.copy(fom = korrigert.fom.plusDays(1), opprettet = korrigert.opprettet.plusSeconds(1))
        repo.lagre(ny.id, listOf(nyVurdering))
        assertThat(steg.utfør(flytkontekst)).isEqualTo(Fullført)
        assertThat(avklaringsbehov.hentÅpneVentebehov()).isEmpty()
        assertThat(InMemoryBrevbestillingRepository.hent(ny.id).single().status).isEqualTo(Status.FORHÅNDSVISNING_KLAR)
    }

    private fun opprettVurderAktivitetsplikt11_7Steg(): VurderAktivitetsplikt11_7Steg =
        VurderAktivitetsplikt11_7Steg.konstruer(inMemoryRepositoryProvider, opprettGatewayProvider())

    private fun opprettGatewayProvider() = createGatewayProvider {
        register<AlleAvskruddUnleash>()
        register<FakeBrevbestillingGateway>()
        register<FakeOppgavestyringGateway>()
    }
}