package no.nav.aap.behandlingsflyt.flyt.testutil

import no.nav.aap.behandlingsflyt.behandling.brev.BrevBehov
import no.nav.aap.behandlingsflyt.behandling.brev.bestilling.BrevbestillingGateway
import no.nav.aap.behandlingsflyt.behandling.brev.bestilling.BrevbestillingReferanse
import no.nav.aap.behandlingsflyt.behandling.brev.bestilling.TypeBrev
import no.nav.aap.behandlingsflyt.kontrakt.behandling.BehandlingReferanse
import no.nav.aap.behandlingsflyt.kontrakt.sak.Saksnummer
import no.nav.aap.behandlingsflyt.sakogbehandling.Ident
import no.nav.aap.brev.kontrakt.Brev
import no.nav.aap.brev.kontrakt.BrevbestillingResponse
import no.nav.aap.brev.kontrakt.Brevtype
import no.nav.aap.brev.kontrakt.MottakerDistStatus
import no.nav.aap.brev.kontrakt.MottakerDto
import no.nav.aap.brev.kontrakt.BrevdataDto
import no.nav.aap.brev.kontrakt.ForenkletBrevbestillingResponse
import no.nav.aap.brev.kontrakt.Signatur
import no.nav.aap.brev.kontrakt.SignaturGrunnlag
import no.nav.aap.brev.kontrakt.Språk
import no.nav.aap.brev.kontrakt.Status
import no.nav.aap.brev.kontrakt.Vedlegg
import no.nav.aap.komponenter.gateway.Factory
import no.nav.aap.komponenter.httpklient.httpclient.tokenprovider.OidcToken
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.time.LocalDateTime
import java.util.*

class FakeBrevbestillingGateway : BrevbestillingGateway {
    private val bestillinger = mutableMapOf<Pair<BehandlingReferanse, String>, BrevbestillingReferanse>()
    private val brevbestillinger = mutableMapOf<BrevbestillingReferanse, BrevbestillingResponse>()
    private val saksnummerPerBrev = mutableMapOf<BrevbestillingReferanse, Saksnummer>()

    override fun bestillBrev(
        saksnummer: Saksnummer,
        brukerIdent: Ident,
        behandlingReferanse: BehandlingReferanse,
        unikReferanse: String,
        brevBehov: BrevBehov,
        vedlegg: Vedlegg?,
        ferdigstillAutomatisk: Boolean,
        signaturer: List<SignaturGrunnlag>,
        brukApiV3: Boolean,
    ): BrevbestillingReferanse {
        return bestillinger.getOrPut(behandlingReferanse to unikReferanse) {
            BrevbestillingReferanse(UUID.randomUUID())
                .also {
                    saksnummerPerBrev[it] = saksnummer
                    brevbestillinger[it] = BrevbestillingResponse(
                        referanse = it.brevbestillingReferanse,
                        brev = null,
                        brevmal = null,
                        brevdata = null,
                        opprettet = LocalDateTime.now(),
                        oppdatert = LocalDateTime.now(),
                        behandlingReferanse = behandlingReferanse.referanse,
                        brevtype = Brevtype.FORHÅNDSVARSEL_BRUDD_AKTIVITETSPLIKT,
                        språk = Språk.NB,
                        status = Status.UNDER_ARBEID
                    )
                }
        }
    }

    override fun hentBrevForSak(saksnummer: Saksnummer, brukertoken: OidcToken): List<ForenkletBrevbestillingResponse> =
        saksnummerPerBrev
            .filterValues { it == saksnummer }
            .keys
            .map { referanse ->
                val brev = hent(referanse)
                ForenkletBrevbestillingResponse(brev.referanse, brev.opprettet, brev.brevtype, brev.status)
            }
            .sortedByDescending { it.opprettet }

    override fun ferdigstill(referanse: BrevbestillingReferanse, signaturer: List<SignaturGrunnlag>, mottakere: List<MottakerDto>): Boolean {
        brevbestillinger[referanse] = hent(referanse).copy(status = Status.FERDIGSTILT)
        return true
    }

    override fun oppdaterMottakere(referanse: BrevbestillingReferanse, mottaker: MottakerDto, kopimottaker: MottakerDto?) {
        brevbestillinger[referanse] = hent(referanse).copy(mottaker = mottaker, kopimottaker = kopimottaker)
    }

    override fun avbryt(bestillingReferanse: BrevbestillingReferanse) {
        brevbestillinger[bestillingReferanse] = hent(bestillingReferanse).copy(status = Status.AVBRUTT)
    }

    override fun gjenoppta(bestillingReferanse: BrevbestillingReferanse) {
        brevbestillinger[bestillingReferanse] = hent(bestillingReferanse).copy(status = Status.UNDER_ARBEID)
    }

    override fun kanDistribuereBrev(
        brukerIdent: String,
        mottakerIdentListe: List<String>,
        brevbestillingReferanse: BrevbestillingReferanse
    ): List<MottakerDistStatus> {
        val brevKanDistribueres = MottakerDistStatus("1234", true)
        val brevKanIkkeDistribueres = MottakerDistStatus("5678", false)
        return listOf(brevKanDistribueres, brevKanIkkeDistribueres)
    }

    override fun kanDistribuereBrevV2(
        brevbestillingReferanse: BrevbestillingReferanse,
        mottakerId: String
    ): Boolean {
        return true
    }

    override fun hent(bestillingReferanse: BrevbestillingReferanse): BrevbestillingResponse {
        return brevbestillinger.getValue(bestillingReferanse)
    }

    override fun oppdater(bestillingReferanse: BrevbestillingReferanse, brev: Brev) {
        brevbestillinger[bestillingReferanse] = hent(bestillingReferanse).copy(brev = brev)
    }

    override fun oppdaterV3(
        bestillingReferanse: BrevbestillingReferanse,
        brevdata: BrevdataDto
    ) {
        brevbestillinger[bestillingReferanse] = hent(bestillingReferanse).copy(brevdata = brevdata)
    }

    override fun oppdaterBrevmal(bestillingReferanse: BrevbestillingReferanse) {
    }

    override fun hentSignaturForhåndsvisning(
        signaturer: List<SignaturGrunnlag>,
        brukerIdent: String,
        typeBrev: TypeBrev
    ): List<Signatur> {
        return signaturer.map { Signatur(it.navIdent, "Nav Enhet") }
    }

    override fun forhåndsvis(
        bestillingReferanse: BrevbestillingReferanse,
        signaturer: List<SignaturGrunnlag>
    ): InputStream {
        return ByteArrayInputStream("test".toByteArray())
    }

    override fun forhåndsvisHtml(
        bestillingReferanse: BrevbestillingReferanse,
        signaturer: List<SignaturGrunnlag>
    ): String {
        return "Brevtekst"
    }

    override fun brevbyggerPreview(
        bestillingReferanse: BrevbestillingReferanse,
        signaturer: List<SignaturGrunnlag>
    ): String {
        return "{}"
    }

    companion object : Factory<BrevbestillingGateway> {
        override fun konstruer(): BrevbestillingGateway = FakeBrevbestillingGateway()
    }
}
