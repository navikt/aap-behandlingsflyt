package no.nav.aap.behandlingsflyt.faktagrunnlag.dokument.dokumentinnhenting

import no.nav.aap.behandlingsflyt.kontrakt.sak.Saksnummer
import no.nav.aap.dokumentinnhenting.kontrakt.AvbruttPåminnelse
import no.nav.aap.dokumentinnhenting.kontrakt.BehandlingsflytToDokumentInnhentingBestillingDto
import no.nav.aap.dokumentinnhenting.kontrakt.DialogmeldingForhåndsvisningDto
import no.nav.aap.dokumentinnhenting.kontrakt.DialogmeldingStatusTilBehandslingsflytDto
import no.nav.aap.dokumentinnhenting.kontrakt.FastlegeDto
import no.nav.aap.dokumentinnhenting.kontrakt.FellesDialogmeldingDto
import no.nav.aap.dokumentinnhenting.kontrakt.ForhåndsvisDialogmeldingDto
import no.nav.aap.dokumentinnhenting.kontrakt.HentDialogmeldingerForSakParams
import no.nav.aap.dokumentinnhenting.kontrakt.HentDokumentoversiktJournalpostListeResponse
import no.nav.aap.dokumentinnhenting.kontrakt.HentFastlegeDto
import no.nav.aap.dokumentinnhenting.kontrakt.HentLegeerklæringForespørslerForSakParams
import no.nav.aap.komponenter.gateway.Gateway
import no.nav.aap.komponenter.httpklient.httpclient.tokenprovider.OidcToken

interface DokumentinnhentingGateway : Gateway {
    fun bestillLegeerklæring(request: BehandlingsflytToDokumentInnhentingBestillingDto): String
    fun legeerklæringStatus(saksnummer: String): List<DialogmeldingStatusTilBehandslingsflytDto>
    fun forhåndsvisDialogmelding(request: ForhåndsvisDialogmeldingDto): DialogmeldingForhåndsvisningDto
    fun hentDialogmeldingerForSak(request: HentDialogmeldingerForSakParams): List<FellesDialogmeldingDto>
    fun hentDokumentoversiktForJournalpostListe(
        journalpostIDer: List<String>,
        currentToken: OidcToken
    ): HentDokumentoversiktJournalpostListeResponse
    fun hentAvbruttePåminnelserForSak(saksnummer: String): List<AvbruttPåminnelse>
    fun hentLegeerklæringForespørslerForSak(requestParams: HentLegeerklæringForespørslerForSakParams): List<FellesDialogmeldingDto>
    fun hentFastlege(request: HentFastlegeDto, currentToken: OidcToken): FastlegeDto
}