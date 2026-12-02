package no.nav.aap.behandlingsflyt.behandling.behandlerdialog

import io.mockk.every
import io.mockk.mockk
import no.nav.aap.behandlingsflyt.BaseApiTest
import no.nav.aap.behandlingsflyt.faktagrunnlag.dokument.MottattDokument
import no.nav.aap.behandlingsflyt.faktagrunnlag.dokument.arbeid.Status
import no.nav.aap.behandlingsflyt.faktagrunnlag.dokument.dokumentinnhenting.DokumentinnhentingGateway
import no.nav.aap.behandlingsflyt.help.opprettInMemorySak
import no.nav.aap.behandlingsflyt.kontrakt.behandling.TypeBehandling
import no.nav.aap.behandlingsflyt.kontrakt.hendelse.InnsendingReferanse
import no.nav.aap.behandlingsflyt.kontrakt.hendelse.InnsendingType
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.Behandling
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.VurderingsbehovOgÅrsak
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.ÅrsakTilOpprettelse
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.Sak
import no.nav.aap.behandlingsflyt.test.Fakes
import no.nav.aap.behandlingsflyt.test.fixedClock
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryBehandlingRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryBehandlingRepository.opprettBehandling
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryMottattDokumentRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemorySakRepository
import no.nav.aap.behandlingsflyt.test.juni
import no.nav.aap.dokumentinnhenting.kontrakt.AvsenderMottakerDto
import no.nav.aap.dokumentinnhenting.kontrakt.BegrensetDokumentInfoDto
import no.nav.aap.dokumentinnhenting.kontrakt.BegrensetJournalpostDto
import no.nav.aap.dokumentinnhenting.kontrakt.DokumentasjonType
import no.nav.aap.dokumentinnhenting.kontrakt.FellesDialogmeldingDto
import no.nav.aap.dokumentinnhenting.kontrakt.HentDialogmeldingerForSakParams
import no.nav.aap.dokumentinnhenting.kontrakt.HentDokumentoversiktJournalpostListeResponse
import no.nav.aap.dokumentinnhenting.kontrakt.InnkommendeUtgående
import no.nav.aap.dokumentinnhenting.kontrakt.MeldingStatusDto
import no.nav.aap.verdityper.dokument.Kanal
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDateTime
import java.util.*

@Fakes
class HentBehandlerDialogServiceTest : BaseApiTest() {

    private val dagensDato = 1 juni 2026
    private val clock = fixedClock(dagensDato)

    private val dokumentinnhentingGateway = mockk<DokumentinnhentingGateway>()
    private val service = HentBehandlerDialogService(
        dokumentinnhentingGateway,
        InMemorySakRepository,
        InMemoryMottattDokumentRepository,
        InMemoryBehandlingRepository,
        clock
    )

    @Test
    fun `hente ut dialogmeldinger, legeerklæring og avbrutte påminnelser`() {
        // arrange
        val sak = opprettInMemorySak()
        val behandling = opprettBehandling(
            sak.id,
            TypeBehandling.Førstegangsbehandling,
            forrigeBehandlingId = null,
            vurderingsbehovOgÅrsak = VurderingsbehovOgÅrsak(listOf(), ÅrsakTilOpprettelse.SØKNAD)
        )

        val saksnummer = sak.saksnummer.toString()
        val journalpostIdSendtMelding1 = "123"
        val journalpostIdSendtMelding2 = "456"
        val journalpostIdMottattMelding = "789"
        val navnSaksbehandler = "Saksbehandler hos NAV"
        val tekstFørsteMelding = "Hei, kan dere sende over legeerklæring for pasienten?"
        val token = getToken()
        val avbruttPåminnelse = no.nav.aap.dokumentinnhenting.kontrakt.AvbruttPåminnelse(
            avbruttAv = "Z123456",
            avbruttTidspunkt = LocalDateTime.now(clock),
            navnBehandler = "Saksbehandler hos NAV",
            tidspunktOpprinneligForespørsel = LocalDateTime.now(clock),
            bestillingId = UUID.randomUUID(),
            behandlingsReferanse = UUID.randomUUID()
        )

        InMemoryMottattDokumentRepository.lagre(
            lagLegeerklæring(journalpostIdMottattMelding, sak, behandling)
        )

        val dialogmeldingerForSakResponse = listOf(
            FellesDialogmeldingDto(
                dialogmeldingReferanse = null,
                innkommendeUtgående = InnkommendeUtgående.UTGÅENDE,
                meldingFraNavn = navnSaksbehandler,
                opprettetTidspunkt = LocalDateTime.now(clock).minusDays(31),
                dokumentasjonsType = DokumentasjonType.MELDING_FRA_NAV,
                tekst = tekstFørsteMelding,
                meldingStatus = MeldingStatusDto.LEVERT,
                journalpostId = journalpostIdSendtMelding1,
                bestillerNavIdent = "Z123456",
                kanSendeManuellPåminnelse = false,
                sisteForespørselSendt = null,
            ),
            FellesDialogmeldingDto(
                dialogmeldingReferanse = null,
                innkommendeUtgående = InnkommendeUtgående.UTGÅENDE,
                meldingFraNavn = navnSaksbehandler,
                opprettetTidspunkt = LocalDateTime.now(clock).minusDays(10),
                dokumentasjonsType = DokumentasjonType.PURRING,
                tekst = null,
                meldingStatus = MeldingStatusDto.LEVERT,
                journalpostId = journalpostIdSendtMelding2,
                kanSendeManuellPåminnelse = false,
                sisteForespørselSendt = null,
            )
        )
        val hentDokumentlisteResponse = HentDokumentoversiktJournalpostListeResponse(
            journalposter = listOf(
                lagBegrensetJournalpostDto(journalpostIdSendtMelding1),
                lagBegrensetJournalpostDto(journalpostIdSendtMelding2),
                lagBegrensetJournalpostDto(journalpostIdMottattMelding, "Fastlege", "Legeerklæring")
            )
        )

        every {
            dokumentinnhentingGateway.hentDialogmeldingerForSak(HentDialogmeldingerForSakParams(saksnummer))
        } returns dialogmeldingerForSakResponse
        every {
            dokumentinnhentingGateway.hentAvbruttePåminnelserForSak(saksnummer)
        } returns listOf(avbruttPåminnelse)
        every {
            dokumentinnhentingGateway.hentDokumentoversiktForJournalpostListe(
                journalpostIDer =
                    listOf(
                        journalpostIdSendtMelding1, journalpostIdSendtMelding2, journalpostIdMottattMelding
                    ),
                currentToken = token
            )
        } returns hentDokumentlisteResponse

        // act
        val result = service.hentDialogForSak(saksnummer, token)

        // assert
        assertThat(result.meldinger.size).isEqualTo(3)
        assertThat(result.meldinger[0].melding.journalpostId).isEqualTo(journalpostIdSendtMelding1)
        assertThat(result.meldinger[1].melding.journalpostId).isEqualTo(journalpostIdSendtMelding2)
        assertThat(result.meldinger[2].melding.journalpostId).isEqualTo(journalpostIdMottattMelding)
        assertThat(result.meldinger[0].melding.tekst).isEqualTo(tekstFørsteMelding)
        assertThat(result.meldinger[0].melding.bestillerNavIdent).isEqualTo("Z123456")
        assertThat(result.meldinger[0].melding.bestillerNavn).isNull()
        assertThat(result.meldinger[1].melding.bestillerNavIdent).isNull()
        assertThat(result.meldinger[2].melding.bestillerNavIdent).isNull()
        assertThat(result.meldinger[2].dokumentIdListe.size).isEqualTo(1)
        assertThat(result.meldinger[2].dokumentIdListe[0].tittel).isEqualTo("Legeerklæring")
        assertThat(result.avbruttePåminnelser).containsExactly(
            AvbruttPåminnelseDto(
                avbruttAv = avbruttPåminnelse.avbruttAv,
                avbruttTidspunkt = avbruttPåminnelse.avbruttTidspunkt,
                navnBehandler = avbruttPåminnelse.navnBehandler,
                tidspunktOpprinneligForespørsel = avbruttPåminnelse.tidspunktOpprinneligForespørsel,
                bestillingId = avbruttPåminnelse.bestillingId,
                behandlingsReferanse = avbruttPåminnelse.behandlingsReferanse
            )
        )
    }

    @Test
    fun `utled kommende meldinger riktig`() {
        val sak = opprettInMemorySak()

        val bestillingId1 = UUID.randomUUID()
        val bestillingId2 = UUID.randomUUID()
        val dialogmeldingerForSakResponse = listOf(
            FellesDialogmeldingDto(
                dialogmeldingReferanse = bestillingId1,
                innkommendeUtgående = InnkommendeUtgående.UTGÅENDE,
                meldingFraNavn = "Saksbehandler hos NAV",
                opprettetTidspunkt = LocalDateTime.now(clock),
                dokumentasjonsType = DokumentasjonType.L40,
                tekst = "Hei, kan dere sende over legeerklæring for bruker?",
                meldingStatus = MeldingStatusDto.LEVERT,
                journalpostId = "123",
                kanSendeManuellPåminnelse = false,
                sisteForespørselSendt = null,
            ),
            FellesDialogmeldingDto(
                dialogmeldingReferanse = bestillingId2,
                innkommendeUtgående = InnkommendeUtgående.UTGÅENDE,
                meldingFraNavn = "Saksbehandler hos NAV",
                opprettetTidspunkt = LocalDateTime.now(clock).minusDays(23),
                dokumentasjonsType = DokumentasjonType.L40,
                tekst = "Hei, kan dere sende over legeerklæring for bruker igjen?",
                meldingStatus = MeldingStatusDto.LEVERT,
                journalpostId = "123",
                kanSendeManuellPåminnelse = false,
                sisteForespørselSendt = null,
            )
        )
        val token = getToken()
        every { dokumentinnhentingGateway.hentDialogmeldingerForSak(any()) } returns dialogmeldingerForSakResponse
        every {
            dokumentinnhentingGateway.hentAvbruttePåminnelserForSak(sak.saksnummer.toString())
        } returns emptyList()
        every {
            dokumentinnhentingGateway.hentDokumentoversiktForJournalpostListe(
                any(), token
            )
        } returns HentDokumentoversiktJournalpostListeResponse(
            journalposter = listOf(
                lagBegrensetJournalpostDto("123")
            )
        )

        val kommendeMeldinger = service.hentDialogForSak(sak.saksnummer.toString(), token).kommendeMeldinger
        assertThat(kommendeMeldinger.size).isEqualTo(1)
        assertThat(kommendeMeldinger[0].bestillingId).isEqualTo(bestillingId1)
    }

    @Test
    fun `Hent ubesvarte forespørsler om legeerklæring for behandling`() {
        val riktigBestillingId = UUID.randomUUID()

        val sak = opprettInMemorySak()
        val behandling = opprettBehandling(
            sak = sak,
            typeBehandling = TypeBehandling.Førstegangsbehandling,
            forrigeBehandlingId = null
        )
        val journalpostIdFørSisteLegeerklæring = "123"
        val journalpostIdEtterSisteLegeerklæring = "456"

        val legeerklæringerForespørsler = listOf(
            FellesDialogmeldingDto(
                dialogmeldingReferanse = riktigBestillingId,
                innkommendeUtgående = InnkommendeUtgående.UTGÅENDE,
                meldingFraNavn = "Saksbehandler hos NAV",
                opprettetTidspunkt = LocalDateTime.now(clock).minusDays(21),
                dokumentasjonsType = DokumentasjonType.L40,
                tekst = "Hei, kan dere sende over legeerklæring for bruker?",
                meldingStatus = MeldingStatusDto.LEVERT,
                journalpostId = journalpostIdFørSisteLegeerklæring,
                kanSendeManuellPåminnelse = false,
                sisteForespørselSendt = null,
            ),
            FellesDialogmeldingDto(
                dialogmeldingReferanse = riktigBestillingId,
                innkommendeUtgående = InnkommendeUtgående.UTGÅENDE,
                meldingFraNavn = "Saksbehandler hos NAV",
                opprettetTidspunkt = LocalDateTime.now(clock).minusDays(1),
                dokumentasjonsType = DokumentasjonType.L40,
                tekst = "Hei, kan du som vikarlege sende på legeerklæring for bruker?",
                meldingStatus = MeldingStatusDto.LEVERT,
                journalpostId = journalpostIdEtterSisteLegeerklæring,
                kanSendeManuellPåminnelse = false,
                sisteForespørselSendt = null,
            )
        )

        InMemoryMottattDokumentRepository.lagre(
            lagLegeerklæring("2345", sak, behandling)
        )

        every {
            dokumentinnhentingGateway.hentLegeerklæringForespørslerForSak(any())
        } returns legeerklæringerForespørsler

        val ubesvarteForespørslerPåSak = service.hentUbesvarteForespørslerOmLegeerklæringer(
            behandling.referanse.referanse
        )

        assertThat(ubesvarteForespørslerPåSak.size).isEqualTo(1)
        assertThat(ubesvarteForespørslerPåSak[0].journalpostId).isEqualTo(journalpostIdEtterSisteLegeerklæring)
    }

    private fun lagLegeerklæring(journalpostId: String, sak: Sak, behandling: Behandling): MottattDokument {
        return MottattDokument(
            InnsendingReferanse(
                type = InnsendingReferanse.Type.JOURNALPOST,
                verdi = journalpostId
            ),
            sak.id,
            behandling.id,
            mottattTidspunkt = LocalDateTime.now(clock).minusDays(3),
            opprettetTid = LocalDateTime.now(clock).minusDays(4),
            type = InnsendingType.LEGEERKLÆRING,
            kanal = Kanal.DIGITAL,
            status = Status.MOTTATT,
            strukturertDokument = null,
            digitalisertAvPostmottak = false
        )
    }

    private fun lagBegrensetJournalpostDto(
        journalpostId: String,
        navn: String = "Saksbehandler hos NAV",
        tittel: String = "Melding"
    ): BegrensetJournalpostDto {
        return BegrensetJournalpostDto(
            journalpostId = journalpostId,
            dokumenter = listOf(
                BegrensetDokumentInfoDto(
                    dokumentInfoId = "99999",
                    tittel = tittel,
                )
            ),
            avsenderMottakerDto = AvsenderMottakerDto(
                id = "123456",
                type = null,
                navn = navn,
            )
        )
    }
}