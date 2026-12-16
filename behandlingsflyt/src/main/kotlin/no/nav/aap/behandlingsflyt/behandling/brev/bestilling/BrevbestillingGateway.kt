package no.nav.aap.behandlingsflyt.behandling.brev.bestilling

import no.nav.aap.behandlingsflyt.behandling.brev.BrevBehov
import no.nav.aap.behandlingsflyt.kontrakt.behandling.BehandlingReferanse
import no.nav.aap.behandlingsflyt.kontrakt.sak.Saksnummer
import no.nav.aap.behandlingsflyt.sakogbehandling.Ident
import no.nav.aap.brev.kontrakt.Brev
import no.nav.aap.brev.kontrakt.BrevbestillingResponse
import no.nav.aap.brev.kontrakt.BrevdataDto
import no.nav.aap.brev.kontrakt.ForenkletBrevbestillingResponse
import no.nav.aap.brev.kontrakt.MottakerDistStatus
import no.nav.aap.brev.kontrakt.MottakerDto
import no.nav.aap.brev.kontrakt.Signatur
import no.nav.aap.brev.kontrakt.SignaturGrunnlag
import no.nav.aap.brev.kontrakt.Vedlegg
import no.nav.aap.komponenter.gateway.Gateway
import no.nav.aap.komponenter.httpklient.httpclient.tokenprovider.OidcToken
import java.io.InputStream

interface BrevbestillingGateway : Gateway {

    fun bestillBrev(
        saksnummer: Saksnummer,
        brukerIdent: Ident,
        behandlingReferanse: BehandlingReferanse,
        unikReferanse: String,
        brevBehov: BrevBehov,
        vedlegg: Vedlegg?,
        ferdigstillAutomatisk: Boolean,
        signaturer: List<SignaturGrunnlag> = emptyList(),
        brukApiV3: Boolean,
    ): BrevbestillingReferanse

    fun ferdigstill(referanse: BrevbestillingReferanse, signaturer: List<SignaturGrunnlag>, mottakere: List<MottakerDto> =  emptyList()): Boolean

    fun oppdaterMottakere(referanse: BrevbestillingReferanse, mottaker: MottakerDto, kopimottaker: MottakerDto? = null)

    fun hent(bestillingReferanse: BrevbestillingReferanse): BrevbestillingResponse

    fun hentBrevForSak(saksnummer: Saksnummer, brukertoken: OidcToken): List<ForenkletBrevbestillingResponse>

    fun oppdater(bestillingReferanse: BrevbestillingReferanse, brev: Brev)

    fun oppdaterV3(bestillingReferanse: BrevbestillingReferanse, brevdata: BrevdataDto)

    fun oppdaterBrevmal(bestillingReferanse: BrevbestillingReferanse)

    fun avbryt(bestillingReferanse: BrevbestillingReferanse)

    fun gjenoppta(bestillingReferanse: BrevbestillingReferanse)

    fun kanDistribuereBrev(brukerIdent: String, mottakerIdentListe: List<String>, brevbestillingReferanse: BrevbestillingReferanse): List<MottakerDistStatus>

    fun kanDistribuereBrevV2(brevbestillingReferanse: BrevbestillingReferanse, mottakerId: String): Boolean

    fun hentSignaturForhåndsvisning(
        signaturer: List<SignaturGrunnlag>,
        brukerIdent: String,
        typeBrev: TypeBrev
    ): List<Signatur>

    fun forhåndsvis(bestillingReferanse: BrevbestillingReferanse, signaturer: List<SignaturGrunnlag>): InputStream
    fun forhåndsvisHtml(bestillingReferanse: BrevbestillingReferanse, signaturer: List<SignaturGrunnlag>): String
    fun brevbyggerPreview(bestillingReferanse: BrevbestillingReferanse, signaturer: List<SignaturGrunnlag>): String
}
