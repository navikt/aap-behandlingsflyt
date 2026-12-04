package no.nav.aap.utenlandsopphold

import io.ktor.client.call.body
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import java.time.LocalDate
import java.time.LocalDateTime
import no.nav.aap.behandlingsflyt.BaseApiTest
import no.nav.aap.behandlingsflyt.faktagrunnlag.dokument.MottattDokument
import no.nav.aap.behandlingsflyt.faktagrunnlag.dokument.arbeid.Status as DokumentStatus
import no.nav.aap.behandlingsflyt.help.opprettInMemorySak
import no.nav.aap.behandlingsflyt.kontrakt.behandling.Status
import no.nav.aap.behandlingsflyt.kontrakt.behandling.TypeBehandling
import no.nav.aap.behandlingsflyt.kontrakt.hendelse.InnsendingReferanse
import no.nav.aap.behandlingsflyt.kontrakt.hendelse.InnsendingType
import no.nav.aap.behandlingsflyt.kontrakt.steg.StegType
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.StegTilstand
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.VurderingsbehovMedPeriode
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.VurderingsbehovOgÅrsak
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.ÅrsakTilOpprettelse
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.StegStatus
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.Vurderingsbehov
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.Sak
import no.nav.aap.behandlingsflyt.test.AzureTokenGen
import no.nav.aap.behandlingsflyt.test.Fakes
import no.nav.aap.behandlingsflyt.test.MockDataSource
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryBehandlingRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryMottattDokumentRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemorySøknadOmUtenlandsoppholdRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.inMemoryRepositoryRegistry
import no.nav.aap.behandlingsflyt.test.testGatewayProvider
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Bruker
import no.nav.aap.verdityper.dokument.Kanal
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

@Fakes
class SøknadOmUtenlandsoppholdGrunnlagApiTest : BaseApiTest() {

    @Test
    fun `skiller vedtatte opphold fra nye opphold og begrunnelsen i denne behandlingen`() {
        val sak = opprettInMemorySak()
        val forrige = opprettBehandling(sak, TypeBehandling.Utenlandsopphold)
        val behandling = opprettBehandling(sak, TypeBehandling.Utenlandsopphold, forrigeBehandlingId = forrige.id)
        val vedtatt = SøknadOmUtenlandsoppholdGrunnlag(
            godkjente = listOf(opphold("SWE", 1, 10, forrige.id)),
            underkjente = emptyList(),
            begrunnelser = listOf(begrunnelse("Vedtatt", forrige.id)),
        )
        InMemorySøknadOmUtenlandsoppholdRepository.lagre(forrige.id, vedtatt)
        InMemorySøknadOmUtenlandsoppholdRepository.lagre(
            behandling.id,
            vedtatt.copy(
                underkjente = listOf(opphold("DNK", 20, 25, behandling.id)),
                begrunnelser = vedtatt.begrunnelser + begrunnelse("Ny", behandling.id),
            )
        )

        val respons = hentGrunnlag(behandling.referanse.referanse.toString())

        assertThat(respons.vedtatteGodkjente.map { it.land }).containsExactly("SWE")
        assertThat(respons.vedtatteBegrunnelser.map { it.begrunnelse }).containsExactly("Vedtatt")
        assertThat(respons.nyeGodkjente).isEmpty()
        assertThat(respons.nyeUnderkjente.map { it.land to it.fom }).containsExactly("DNK" to LocalDate.of(2026, 1, 20))
        assertThat(respons.begrunnelse?.begrunnelse).isEqualTo("Ny")
        assertThat(respons.begrunnelse?.utfall).isEqualTo(SøknadOmUtenlandsoppholdUtfall.UNDERKJENT)
    }

    @Test
    fun `viser slettede opphold og erstatningen blant de nye`() {
        val sak = opprettInMemorySak()
        val forrige = opprettBehandling(sak, TypeBehandling.Utenlandsopphold)
        val behandling = opprettBehandling(sak, TypeBehandling.Utenlandsopphold, forrigeBehandlingId = forrige.id)
        val uendret = opphold("SWE", 1, 10, forrige.id)
        val vedtatt = SøknadOmUtenlandsoppholdGrunnlag(
            godkjente = listOf(uendret),
            underkjente = listOf(opphold("DNK", 20, 25, forrige.id)),
            begrunnelser = listOf(begrunnelse("Vedtatt", forrige.id)),
        )
        InMemorySøknadOmUtenlandsoppholdRepository.lagre(forrige.id, vedtatt)
        InMemorySøknadOmUtenlandsoppholdRepository.lagre(
            behandling.id,
            vedtatt.copy(
                godkjente = listOf(uendret, opphold("DNK", 21, 26, behandling.id)),
                underkjente = emptyList(),
                begrunnelser = vedtatt.begrunnelser + begrunnelse("Ny", behandling.id),
            )
        )

        val respons = hentGrunnlag(behandling.referanse.referanse.toString())

        assertThat(respons.nyeGodkjente.map { it.fom }).containsExactly(LocalDate.of(2026, 1, 21))
        assertThat(respons.slettedeUnderkjente.map { it.fom }).containsExactly(LocalDate.of(2026, 1, 20))
        assertThat(respons.slettedeGodkjente).isEmpty()
    }

    @Test
    fun `vedtatte opphold kan bare endres i manuelt opprettet behandling med vedtatte opphold`() {
        val sak = opprettInMemorySak()
        val forrige = opprettBehandling(sak, TypeBehandling.Utenlandsopphold)
        InMemorySøknadOmUtenlandsoppholdRepository.lagre(
            forrige.id,
            SøknadOmUtenlandsoppholdGrunnlag(listOf(opphold("SWE", 1, 10, forrige.id)), emptyList(), emptyList()),
        )
        val søknad = opprettBehandling(sak, TypeBehandling.Utenlandsopphold, forrigeBehandlingId = forrige.id)
        val manuell = opprettManuellBehandling(sak, forrigeBehandlingId = forrige.id)
        val manuellUtenVedtatte = opprettManuellBehandling(opprettInMemorySak(), forrigeBehandlingId = null)

        assertThat(hentGrunnlag(søknad.referanse.referanse.toString()).kanEndreVedtatte).isFalse
        assertThat(hentGrunnlag(manuell.referanse.referanse.toString()).kanEndreVedtatte).isTrue
        assertThat(hentGrunnlag(manuellUtenVedtatte.referanse.referanse.toString()).kanEndreVedtatte).isFalse
    }

    @Test
    fun `viser journalpost for tilknyttet søknad`() {
        val sak = opprettInMemorySak()
        val behandling = opprettBehandling(sak, TypeBehandling.Utenlandsopphold)
        lagreSøknad(behandling.sakId, behandling.id, "journalpost-123", DokumentStatus.BEHANDLET)

        val respons = hentGrunnlag(behandling.referanse.referanse.toString())

        assertThat(respons.journalpostId).isEqualTo("journalpost-123")
        assertThat(respons.behandledeSøknaderOmUtenlandsoppholdJournalpostIder).contains("journalpost-123")
    }

    @Test
    fun `manuelt opprettet behandling har ingen journalpost`() {
        val sak = opprettInMemorySak()
        val behandling = opprettManuellBehandling(sak, forrigeBehandlingId = null)

        val respons = hentGrunnlag(behandling.referanse.referanse.toString())

        assertThat(respons.journalpostId).isNull()
    }

    @Test
    fun `viser ubehandlede søknader separat fra behandlede`() {
        val sak = opprettInMemorySak()
        val behandling = opprettBehandling(sak, TypeBehandling.Utenlandsopphold)
        lagreSøknad(sak.id, null, "ubehandlet-456", DokumentStatus.MOTTATT)

        val respons = hentGrunnlag(behandling.referanse.referanse.toString())

        assertThat(respons.behandledeSøknaderOmUtenlandsoppholdJournalpostIder).doesNotContain("ubehandlet-456")
        assertThat(respons.ubehandledeSøknaderOmUtenlandsoppholdJournalpostIder).containsExactly("ubehandlet-456")
    }

    @Test
    fun `saksbehandler har tilgang til å saksbehandle når aktivt steg er vurder søknad om utenlandsopphold`() {
        val behandling = opprettBehandling(opprettInMemorySak(), TypeBehandling.Utenlandsopphold)
        InMemoryBehandlingRepository.leggTilNyttAktivtSteg(
            behandling.id,
            StegTilstand(
                stegType = StegType.VURDER_SØKNAD_UTENLANDSOPPHOLD,
                stegStatus = StegStatus.AVKLARINGSPUNKT
            )
        )

        val respons = hentGrunnlag(behandling.referanse.referanse.toString())

        assertThat(respons.harTilgangTilÅSaksbehandle).isTrue
    }

    @Test
    fun `saksbehandler har ikke tilgang til å saksbehandle når behandlingen er vedtatt`() {
        val behandling = opprettBehandling(opprettInMemorySak(), TypeBehandling.Utenlandsopphold)
        InMemoryBehandlingRepository.oppdaterBehandlingStatus(behandling.id, Status.IVERKSETTES)

        val respons = hentGrunnlag(behandling.referanse.referanse.toString())

        assertThat(respons.harTilgangTilÅSaksbehandle).isFalse
    }

    private fun hentGrunnlag(referanse: String): SøknadOmUtenlandsoppholdGrunnlagResponse {
        lateinit var respons: SøknadOmUtenlandsoppholdGrunnlagResponse
        testApplication {
            installApplication { api() }

            val response = createClient().get(url(referanse)) {
                bearerAuth(AzureTokenGen("behandlingsflyt").generate(false, "behandlingsflyt", "Z123456"))
            }

            assertThat(response.status).isEqualTo(HttpStatusCode.OK)
            respons = response.body()
        }
        return respons
    }

    private fun com.papsign.ktor.openapigen.route.path.normal.NormalOpenAPIRoute.api() =
        søknadOmUtenlandsoppholdGrunnlagApi(
            dataSource = MockDataSource(),
            repositoryRegistry = inMemoryRepositoryRegistry,
            gatewayProvider = testGatewayProvider(),
        )

    private fun opprettManuellBehandling(sak: Sak, forrigeBehandlingId: BehandlingId?) =
        InMemoryBehandlingRepository.opprettBehandling(
            sak.id,
            typeBehandling = TypeBehandling.Utenlandsopphold,
            forrigeBehandlingId = forrigeBehandlingId,
            vurderingsbehovOgÅrsak = VurderingsbehovOgÅrsak(
                vurderingsbehov = listOf(VurderingsbehovMedPeriode(Vurderingsbehov.SØKNAD_UTENLANDSOPPHOLD)),
                årsak = ÅrsakTilOpprettelse.MANUELL_OPPRETTELSE,
            ),
        )

    private fun lagreSøknad(
        sakId: no.nav.aap.behandlingsflyt.sakogbehandling.sak.SakId,
        behandlingId: BehandlingId?,
        journalpostId: String,
        status: DokumentStatus,
    ) {
        InMemoryMottattDokumentRepository.lagre(
            MottattDokument(
                referanse = InnsendingReferanse(InnsendingReferanse.Type.JOURNALPOST, journalpostId),
                sakId = sakId,
                behandlingId = behandlingId,
                mottattTidspunkt = LocalDateTime.now(),
                type = InnsendingType.SØKNAD_UTENLANDSOPPHOLD,
                kanal = Kanal.DIGITAL,
                status = status,
                strukturertDokument = null,
            )
        )
    }

    private fun url(referanse: String) = "/api/behandling/$referanse/grunnlag/soknad-om-utenlandsopphold"

    private fun opphold(land: String, fraDag: Int, tilDag: Int, behandlingId: BehandlingId) = Opphold(
        land,
        Periode(LocalDate.of(2026, 1, fraDag), LocalDate.of(2026, 1, tilDag)),
        Bruker("Z123456"),
        LocalDateTime.now(),
        behandlingId,
    )

    private fun begrunnelse(tekst: String, behandlingId: BehandlingId) =
        SøknadOmUtenlandsoppholdBegrunnelse(
            SøknadOmUtenlandsoppholdUtfall.UNDERKJENT,
            tekst,
            Bruker("Z123456"),
            LocalDateTime.now(),
            behandlingId,
        )
}
