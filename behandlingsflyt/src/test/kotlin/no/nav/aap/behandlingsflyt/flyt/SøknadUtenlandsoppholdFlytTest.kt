package no.nav.aap.behandlingsflyt.flyt

import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løsning.SøknadUtenlandsoppholdLøsning
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løsning.UtenlandsoppholdDto
import no.nav.aap.behandlingsflyt.behandling.brev.BrevUtlederService
import no.nav.aap.behandlingsflyt.behandling.brev.VedtakUtenlandsopphold
import no.nav.aap.behandlingsflyt.behandling.brev.bestilling.TypeBrev
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.kontrakt.behandling.Status
import no.nav.aap.behandlingsflyt.kontrakt.behandling.TypeBehandling
import no.nav.aap.behandlingsflyt.kontrakt.hendelse.InnsendingReferanse
import no.nav.aap.behandlingsflyt.kontrakt.hendelse.dokumenter.SøknadUtenlandsoppholdV1
import no.nav.aap.behandlingsflyt.kontrakt.steg.StegType
import no.nav.aap.behandlingsflyt.repository.postgresRepositoryRegistry
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingRepository
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingService
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.ÅrsakTilOpprettelse
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.Sak
import no.nav.aap.behandlingsflyt.test.AlleAvskruddUnleash
import no.nav.aap.behandlingsflyt.test.januar
import no.nav.aap.komponenter.dbconnect.transaction
import no.nav.aap.komponenter.httpklient.exception.UgyldigForespørselException
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.utenlandsopphold.SøknadOmUtenlandsoppholdRepository
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import no.nav.aap.utenlandsopphold.SøknadOmUtenlandsoppholdUtfall
import no.nav.aap.utenlandsopphold.SøknadOmUtenlandsoppholdUtfall.DELVIS_GODKJENT
import no.nav.aap.utenlandsopphold.SøknadOmUtenlandsoppholdUtfall.ENDRET
import no.nav.aap.utenlandsopphold.SøknadOmUtenlandsoppholdUtfall.GODKJENT
import no.nav.aap.utenlandsopphold.SøknadOmUtenlandsoppholdUtfall.UNDERKJENT
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import java.time.LocalDate

class SøknadUtenlandsoppholdFlytTest : AbstraktFlytOrkestratorSnapshotTest(AlleAvskruddUnleash::class) {

    lateinit var sak: Sak

    @BeforeAll
    fun settOppFGB() = snapshotEtterSetup {
        sak = happyCaseFørstegangsbehandling(sendMeldekort = false)
    }

    @Test
    fun `søknad om opphold i utlandet gir egen behandling som avsluttes etter vurdering og vedtaksbrev`() {
        val førstegangsbehandling = hentSisteOpprettedeBehandlingForSak(sak.id)
        val mottattDato = 1 januar 2026

        sak.sendInnSøknadUtenlandsopphold(mottattTidspunkt = mottattDato.atStartOfDay())
            .medKontekst {
                assertThat(behandling.typeBehandling()).isEqualTo(TypeBehandling.Utenlandsopphold)
                assertThat(behandling.referanse).isNotEqualTo(førstegangsbehandling.referanse)
                assertThat(behandling.forrigeBehandlingId).isNull()
                assertThat(behandling.aktivtSteg()).isEqualTo(StegType.VURDER_SØKNAD_UTENLANDSOPPHOLD)
                assertThat(avklaringsbehovSomMåLøses.map { it.definisjon })
                    .containsOnly(Definisjon.VURDER_SØKNAD_UTENLANDSOPPHOLD)
            }
            .løsAvklaringsBehov(løsning(godkjente = listOf(opphold("SWE", 1, 10))))
            .medKontekst {
                assertThat(behandling.aktivtSteg()).isEqualTo(StegType.BREV)
                assertThat(avklaringsbehovSomMåLøses.map { it.definisjon })
                    .containsOnly(Definisjon.SKRIV_VEDTAKSBREV)
                val brevbehov = hentBrevbehov()
                assertThat(brevbehov.søknadMottattDato).isEqualTo(mottattDato)
                assertThat(brevbehov.omsøkteOpphold).isEmpty()
            }
            .løsVedtaksbrev(TypeBrev.UTENLANDSOPPHOLD_INNVILGELSE)
            .medKontekst { assertThat(behandling.status()).isEqualTo(Status.AVSLUTTET) }

        assertThat(hentBehandling(førstegangsbehandling.referanse).status()).isEqualTo(Status.AVSLUTTET)
        assertThat(hentUtenlandsoppholdbehandlinger()).hasSize(1)
    }

    @Test
    fun `delvis godkjenning av utenlandsopphold bruker brevmalen for delvis innvilgelse`() {
        val mottattDato = 1 januar 2026
        val søknad = SøknadUtenlandsoppholdV1(
            mottattDato = mottattDato,
            omsøkteOpphold = listOf(
                SøknadUtenlandsoppholdV1.OmsøktOpphold("SWE", 1 januar 2026, 10 januar 2026)
            )
        )
        sak.sendInnSøknadUtenlandsopphold(mottattTidspunkt = mottattDato.atStartOfDay(), søknad = søknad)
            .løsAvklaringsBehov(
                løsning(
                    godkjente = listOf(opphold("SWE", 1, 5)),
                    underkjente = listOf(opphold("SWE", 6, 10)),
                    utfall = DELVIS_GODKJENT
                )
            )
            .medKontekst {
                assertThat(avklaringsbehovSomMåLøses.map { it.definisjon })
                    .containsOnly(Definisjon.SKRIV_VEDTAKSBREV)
                val brevbehov = hentBrevbehov()
                assertThat(brevbehov.søknadMottattDato).isEqualTo(mottattDato)
                assertThat(brevbehov.omsøkteOpphold)
                    .containsExactly(VedtakUtenlandsopphold.OmsøktOpphold("SWE", 1 januar 2026, 10 januar 2026))
            }
            .løsVedtaksbrev(TypeBrev.UTENLANDSOPPHOLD_DELVIS_INNVILGELSE)
            .medKontekst { assertThat(behandling.status()).isEqualTo(Status.AVSLUTTET) }
    }

    @Test
    fun `ingen endring avslutter behandlingen uten vedtaksbrev og beholder grunnlaget fra forrige behandling`() {
        val første = sak.sendInnSøknadUtenlandsopphold()
        første.løsAvklaringsBehov(løsning(godkjente = listOf(opphold("SWE", 1, 10))))
            .løsVedtaksbrev(TypeBrev.UTENLANDSOPPHOLD_INNVILGELSE)

        val andre = opprettManuellUtenlandsoppholdBehandling()
        prosesserBehandling(andre)
        hentBehandling(andre.referanse)
            .løsAvklaringsBehov(løsning(utfall = SøknadOmUtenlandsoppholdUtfall.SKAL_IKKE_VURDERES))
            .medKontekst {
                assertThat(behandling.status()).isEqualTo(Status.AVSLUTTET)
                assertThat(avklaringsbehovSomMåLøses).isEmpty()
            }

        val grunnlagAndre = hentGrunnlag(andre.id)
        assertThat(grunnlagAndre.alleOpphold()).isEqualTo(hentGrunnlag(første.id).alleOpphold())
        assertThat(grunnlagAndre.begrunnelser.last().utfall).isEqualTo(SøknadOmUtenlandsoppholdUtfall.SKAL_IKKE_VURDERES)
    }

    @Test
    fun `søknad om opphold i utlandet kan opprettes manuelt`() {
        val behandling = opprettManuellUtenlandsoppholdBehandling()
        prosesserBehandling(behandling)

        hentBehandling(behandling.referanse).medKontekst {
            assertThat(this.behandling.typeBehandling()).isEqualTo(TypeBehandling.Utenlandsopphold)
            assertThat(this.behandling.aktivtSteg()).isEqualTo(StegType.VURDER_SØKNAD_UTENLANDSOPPHOLD)
        }
        val vurderingsbehovOgÅrsak = dataSource.transaction { connection ->
            postgresRepositoryRegistry.provider(connection).provide<BehandlingRepository>()
                .hentVurderingsbehovOgÅrsaker(behandling.id).single()
        }
        assertThat(vurderingsbehovOgÅrsak.årsak).isEqualTo(ÅrsakTilOpprettelse.MANUELL_OPPRETTELSE)
        assertThat(vurderingsbehovOgÅrsak.beskrivelse).isEqualTo("Bruker har ringt inn")
    }

    @Test
    fun `manuell opprettelse avvises mens en behandling er åpen`() {
        val åpen = sak.sendInnSøknadUtenlandsopphold()

        assertThatThrownBy { opprettManuellUtenlandsoppholdBehandling() }
            .isInstanceOf(UgyldigForespørselException::class.java)

        assertThat(hentUtenlandsoppholdbehandlinger().map { it.id }).containsExactly(åpen.id)
    }

    @Test
    fun `søknad som kommer inn mens en behandling er åpen settes i kø og behandles når den åpne er ferdig`() {
        val førsteReferanse = InnsendingReferanse(journalpostId())
        val første = sak.sendInnSøknadUtenlandsopphold(referanse = førsteReferanse)

        sak.sendInnSøknadUtenlandsopphold()
        sak.sendInnSøknadUtenlandsopphold(referanse = førsteReferanse)
        assertThat(hentUtenlandsoppholdbehandlinger().map { it.id }).containsExactly(første.id)

        første.løsAvklaringsBehov(løsning(godkjente = listOf(opphold("SWE", 1, 10))))
            .løsVedtaksbrev(TypeBrev.UTENLANDSOPPHOLD_INNVILGELSE)

        val behandlinger = hentUtenlandsoppholdbehandlinger()
        assertThat(behandlinger).hasSize(2)
        val andre = behandlinger.single { it.id != første.id }
        assertThat(andre.forrigeBehandlingId).isEqualTo(første.id)
        assertThat(andre.status()).isEqualTo(Status.UTREDES)
        assertThat(andre.aktivtSteg()).isEqualTo(StegType.VURDER_SØKNAD_UTENLANDSOPPHOLD)

        assertThatThrownBy { andre.løsAvklaringsBehov(løsning(godkjente = listOf(opphold("ESP", 10, 20)))) }
            .isInstanceOf(UgyldigForespørselException::class.java)

        andre.løsAvklaringsBehov(løsning(underkjente = listOf(opphold("ESP", 11, 20)), utfall = UNDERKJENT))
            .løsVedtaksbrev(TypeBrev.UTENLANDSOPPHOLD_AVSLAG)
            .medKontekst { assertThat(behandling.status()).isEqualTo(Status.AVSLUTTET) }
        assertThat(hentUtenlandsoppholdbehandlinger()).hasSize(2)

        val vedtatt = hentGrunnlag(første.id)
        val grunnlag = hentGrunnlag(andre.id)
        assertThat(grunnlag.godkjente).isEqualTo(vedtatt.godkjente)
        assertThat(grunnlag.godkjente.single().vurdertIBehandling).isEqualTo(første.id)
        assertThat(grunnlag.underkjente.single().vurdertIBehandling).isEqualTo(andre.id)
        assertThat(grunnlag.begrunnelser.map { it.vurdertIBehandling }).containsExactly(første.id, andre.id)
        assertThat(grunnlag.begrunnelser.map { it.utfall }).containsExactly(GODKJENT, UNDERKJENT)
    }

    @Test
    fun `søknad kan ikke endre vedtatte opphold, men manuell behandling bruker brevmalen for endret avslag`() {
        val første = sak.sendInnSøknadUtenlandsopphold()
        første.løsAvklaringsBehov(løsning(godkjente = listOf(opphold("DNK", 1, 10))))
            .løsVedtaksbrev(TypeBrev.UTENLANDSOPPHOLD_INNVILGELSE)

        val søknad = sak.sendInnSøknadUtenlandsopphold()
        val endring = løsning(
            underkjente = listOf(opphold("DNK", 1, 7)),
            slettede = listOf(LocalDate.of(2026, 1, 1)),
            utfall = ENDRET,
        )
        assertThatThrownBy { søknad.løsAvklaringsBehov(endring) }
            .isInstanceOf(UgyldigForespørselException::class.java)
        søknad.løsAvklaringsBehov(løsning(godkjente = listOf(opphold("SWE", 20, 25))))
            .løsVedtaksbrev(TypeBrev.UTENLANDSOPPHOLD_INNVILGELSE)

        val manuell = opprettManuellUtenlandsoppholdBehandling()
        prosesserBehandling(manuell)
        hentBehandling(manuell.referanse)
            .løsAvklaringsBehov(endring)
            .medKontekst {
                val brevbehov = hentBrevbehov()
                assertThat(brevbehov.søknadMottattDato).isNull()
                assertThat(brevbehov.omsøkteOpphold).isEmpty()
            }
            .løsVedtaksbrev(TypeBrev.UTENLANDSOPPHOLD_ENDRET_AVSLAG)
            .medKontekst {
                assertThat(behandling.status()).isEqualTo(Status.AVSLUTTET)
                assertThat(avklaringsbehovSomMåLøses).isEmpty()
            }

        val grunnlag = hentGrunnlag(manuell.id)
        assertThat(grunnlag.godkjente.map { it.land }).containsExactly("SWE")
        val endret = grunnlag.underkjente.single()
        assertThat(endret.periode.tom).isEqualTo(LocalDate.of(2026, 1, 7))
        assertThat(endret.vurdertIBehandling).isEqualTo(manuell.id)
        assertThat(hentGrunnlag(første.id).godkjente.single().periode.tom).isEqualTo(LocalDate.of(2026, 1, 10))
    }

    @Test
    fun `endring med både godkjent og underkjent opphold bruker brevmalen for endret innvilgelse`() {
        sak.sendInnSøknadUtenlandsopphold()
            .løsAvklaringsBehov(løsning(godkjente = listOf(opphold("DNK", 1, 10))))
            .løsVedtaksbrev(TypeBrev.UTENLANDSOPPHOLD_INNVILGELSE)

        val manuell = opprettManuellUtenlandsoppholdBehandling()
        prosesserBehandling(manuell)
        hentBehandling(manuell.referanse)
            .løsAvklaringsBehov(
                løsning(
                    godkjente = listOf(opphold("DNK", 1, 4)),
                    underkjente = listOf(opphold("DNK", 5, 10)),
                    slettede = listOf(LocalDate.of(2026, 1, 1)),
                    utfall = ENDRET
                )
            )
            .løsVedtaksbrev(TypeBrev.UTENLANDSOPPHOLD_ENDRET_INNVILGELSE)
            .medKontekst { assertThat(behandling.status()).isEqualTo(Status.AVSLUTTET) }
    }

    @Test
    fun `endring som bare sletter et opphold gir ikke brev selv om et tidligere godkjent opphold gjenstår`() {
        sak.sendInnSøknadUtenlandsopphold()
            .løsAvklaringsBehov(løsning(godkjente = listOf(opphold("DNK", 1, 10), opphold("SWE", 20, 25))))
            .løsVedtaksbrev(TypeBrev.UTENLANDSOPPHOLD_INNVILGELSE)

        val manuell = opprettManuellUtenlandsoppholdBehandling()
        prosesserBehandling(manuell)
        hentBehandling(manuell.referanse)
            .løsAvklaringsBehov(løsning(slettede = listOf(LocalDate.of(2026, 1, 1)), utfall = ENDRET))
            .medKontekst {
                assertThat(behandling.status()).isEqualTo(Status.AVSLUTTET)
                assertThat(avklaringsbehovSomMåLøses).isEmpty()
            }
        assertThat(hentGrunnlag(manuell.id).godkjente.map { it.land }).containsExactly("SWE")
    }

    private fun løsning(
        godkjente: List<UtenlandsoppholdDto> = emptyList(),
        underkjente: List<UtenlandsoppholdDto> = emptyList(),
        slettede: List<LocalDate> = emptyList(),
        utfall: SøknadOmUtenlandsoppholdUtfall = GODKJENT,
    ) = SøknadUtenlandsoppholdLøsning(
        nyeGodkjente = godkjente,
        nyeUnderkjente = underkjente,
        slettede = slettede,
        utfall = utfall,
        begrunnelse = "Vurdert",
    )

    private fun opphold(land: String, fraDag: Int, tilDag: Int) =
        UtenlandsoppholdDto(land, LocalDate.of(2026, 1, fraDag), LocalDate.of(2026, 1, tilDag))

    private fun BehandlingInfo.hentBrevbehov(): VedtakUtenlandsopphold {
        val brevbehov = BrevUtlederService(repositoryProvider, gatewayProvider)
            .utledBehovForMeldingOmVedtak(behandling.id, Periode(1 januar 2026, 31 januar 2026))
        return brevbehov as VedtakUtenlandsopphold
    }

    private fun hentGrunnlag(behandlingId: BehandlingId) = dataSource.transaction(readOnly = true) { connection ->
        postgresRepositoryRegistry.provider(connection).provide<SøknadOmUtenlandsoppholdRepository>()
            .hentHvisEksisterer(behandlingId)!!
    }

    private fun opprettManuellUtenlandsoppholdBehandling() = dataSource.transaction { connection ->
        BehandlingService(postgresRepositoryRegistry.provider(connection), gatewayProvider)
            .opprettManuellUtenlandsoppholdBehandling(sak.id, beskrivelse = "Bruker har ringt inn")
    }

    private fun hentUtenlandsoppholdbehandlinger() = dataSource.transaction { connection ->
        postgresRepositoryRegistry.provider(connection)
            .provide<BehandlingRepository>()
            .hentAlleFor(sak.id, listOf(TypeBehandling.Utenlandsopphold))
    }
}
