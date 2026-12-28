package no.nav.aap.behandlingsflyt.integrasjon.brev

import no.nav.aap.barnetillegg.VurderingAvForeldreAnsvar
import no.nav.aap.behandlingsflyt.behandling.brev.Arbeidssøker
import no.nav.aap.behandlingsflyt.behandling.brev.AvslagBrev
import no.nav.aap.behandlingsflyt.behandling.brev.BrevBehov
import no.nav.aap.behandlingsflyt.behandling.brev.ForholdTilAndreYtelser
import no.nav.aap.behandlingsflyt.behandling.brev.GrunnlagBeregning
import no.nav.aap.behandlingsflyt.behandling.brev.Innvilgelse
import no.nav.aap.behandlingsflyt.behandling.brev.KlageOpprettholdelse
import no.nav.aap.behandlingsflyt.behandling.brev.TilkjentYtelse
import no.nav.aap.behandlingsflyt.behandling.brev.UtvidVedtakslengde
import no.nav.aap.behandlingsflyt.behandling.brev.Vedtak11_18OpphørDelvisUfør
import no.nav.aap.behandlingsflyt.behandling.brev.Vedtak11_18OpphørFullUfør
import no.nav.aap.behandlingsflyt.behandling.brev.VedtakEndringDødsfall
import no.nav.aap.behandlingsflyt.behandling.brev.VedtakUtenlandsopphold
import no.nav.aap.behandlingsflyt.behandling.brev.VurderesForUføretrygd
import no.nav.aap.behandlingsflyt.behandling.brev.VurderesForUføretrygdV2
import no.nav.aap.behandlingsflyt.behandling.brev.YrkesskadeBeregningBrev
import no.nav.aap.behandlingsflyt.behandling.brev.bestilling.BrevbestillingGateway
import no.nav.aap.behandlingsflyt.behandling.brev.bestilling.BrevbestillingReferanse
import no.nav.aap.behandlingsflyt.behandling.brev.bestilling.HåndterConflictResponseHandler
import no.nav.aap.behandlingsflyt.behandling.brev.bestilling.TypeBrev
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Avslagsårsak
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.beregning.ÅrsakBeregningstidspunkt
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.beregning.ÅrsakYtterligereNedsatt
import no.nav.aap.behandlingsflyt.kontrakt.behandling.BehandlingReferanse
import no.nav.aap.behandlingsflyt.kontrakt.sak.Saksnummer
import no.nav.aap.behandlingsflyt.prometheus
import no.nav.aap.behandlingsflyt.sakogbehandling.Ident
import no.nav.aap.brev.kontrakt.AvbrytBrevbestillingRequest
import no.nav.aap.brev.kontrakt.BestillBrevResponse
import no.nav.aap.brev.kontrakt.BestillBrevV2Request
import no.nav.aap.brev.kontrakt.Brev
import no.nav.aap.brev.kontrakt.BrevbestillingResponse
import no.nav.aap.brev.kontrakt.BrevdataDto
import no.nav.aap.brev.kontrakt.Brevtype
import no.nav.aap.brev.kontrakt.Faktagrunnlag
import no.nav.aap.brev.kontrakt.FerdigstillBrevRequest
import no.nav.aap.brev.kontrakt.ForenkletBrevbestillingResponse
import no.nav.aap.brev.kontrakt.ForhandsvisBrevRequest
import no.nav.aap.brev.kontrakt.GjenopptaBrevbestillingRequest
import no.nav.aap.brev.kontrakt.HentSignaturerRequest
import no.nav.aap.brev.kontrakt.HentSignaturerResponse
import no.nav.aap.brev.kontrakt.KanDistribuereBrevReponse
import no.nav.aap.brev.kontrakt.KanDistribuereBrevRequest
import no.nav.aap.brev.kontrakt.KanDistribuereBrevV2Request
import no.nav.aap.brev.kontrakt.MottakerDistStatus
import no.nav.aap.brev.kontrakt.MottakerDto
import no.nav.aap.brev.kontrakt.OppdaterBrevmalRequest
import no.nav.aap.brev.kontrakt.OppdaterMottakereRequest
import no.nav.aap.brev.kontrakt.Signatur
import no.nav.aap.brev.kontrakt.SignaturGrunnlag
import no.nav.aap.brev.kontrakt.Språk
import no.nav.aap.brev.kontrakt.Vedlegg
import no.nav.aap.komponenter.config.requiredConfigForKey
import no.nav.aap.komponenter.gateway.Factory
import no.nav.aap.komponenter.httpklient.httpclient.ClientConfig
import no.nav.aap.komponenter.httpklient.httpclient.Header
import no.nav.aap.komponenter.httpklient.httpclient.RestClient
import no.nav.aap.komponenter.httpklient.httpclient.error.BadRequestHttpResponsException
import no.nav.aap.komponenter.httpklient.httpclient.post
import no.nav.aap.komponenter.httpklient.httpclient.put
import no.nav.aap.komponenter.httpklient.httpclient.request.GetRequest
import no.nav.aap.komponenter.httpklient.httpclient.request.PostRequest
import no.nav.aap.komponenter.httpklient.httpclient.request.PutRequest
import no.nav.aap.komponenter.httpklient.httpclient.tokenprovider.OidcToken
import no.nav.aap.komponenter.httpklient.httpclient.tokenprovider.azurecc.AzureM2MTokenProvider
import no.nav.aap.komponenter.httpklient.httpclient.tokenprovider.azurecc.AzureOBOTokenProvider
import no.nav.aap.komponenter.json.DefaultJsonMapper
import no.nav.aap.meldeplikt.MeldepliktGrunnlag
import org.slf4j.LoggerFactory
import java.io.InputStream
import java.net.URI

class BrevGateway : BrevbestillingGateway {

    companion object : Factory<BrevbestillingGateway> {
        override fun konstruer(): BrevbestillingGateway {
            return BrevGateway()
        }
    }

    private val log = LoggerFactory.getLogger(javaClass)

    private val baseUri = URI.create(requiredConfigForKey("INTEGRASJON_BREV_URL"))
    val config = ClientConfig(
        scope = requiredConfigForKey("INTEGRASJON_BREV_SCOPE"),
    )

    private val client = RestClient(
        config = config,
        tokenProvider = AzureM2MTokenProvider,
        responseHandler = HåndterConflictResponseHandler(),
        prometheus = prometheus
    )

    private val oboClient by lazy {
        RestClient.withDefaultResponseHandler(
            config = config,
            tokenProvider = AzureOBOTokenProvider,
            prometheus = prometheus
        )
    }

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
        val request = BestillBrevV2Request(
            saksnummer = saksnummer.toString(),
            brukerIdent = brukerIdent.identifikator,
            behandlingReferanse = behandlingReferanse.referanse,
            brevtype = mapTypeBrev(brevBehov.typeBrev),
            unikReferanse = unikReferanse,
            sprak = Språk.NB, // TODO språk
            faktagrunnlag = mapFaktagrunnlag(brevBehov),
            ferdigstillAutomatisk = ferdigstillAutomatisk,
            signaturer = signaturer,
            vedlegg = vedlegg?.let { setOf(it) }.orEmpty()
        )
        val httpRequest = PostRequest(
            body = request,
            additionalHeaders = listOf(
                Header("Accept", "application/json")
            )
        )

        val path = if (brukApiV3) {
            "/api/v3/bestill"
        } else {
            "/api/v2/bestill"
        }

        val url = baseUri.resolve(path)

        val response: BestillBrevResponse = requireNotNull(
            client.post(
                uri = url,
                request = httpRequest,
                mapper = { body, _ ->
                    DefaultJsonMapper.fromJson(body)
                })
        )

        return BrevbestillingReferanse(response.referanse)
    }

    override fun ferdigstill(
        referanse: BrevbestillingReferanse,
        signaturer: List<SignaturGrunnlag>,
        mottakere: List<MottakerDto>
    ): Boolean {
        val url = baseUri.resolve("/api/ferdigstill")

        val request = PostRequest(
            body = FerdigstillBrevRequest(referanse.brevbestillingReferanse, signaturer, mottakere),
            additionalHeaders = listOf(
                Header("Accept", "application/json")
            )
        )

        try {
            client.post<_, Unit>(
                uri = url,
                request = request
            )
        } catch (_: BadRequestHttpResponsException) {
            log.warn("Bad request i response for ferdigstilling av brev.")
            return false
        }

        return true
    }

    override fun oppdaterMottakere(
        referanse: BrevbestillingReferanse,
        mottaker: MottakerDto,
        kopimottaker: MottakerDto?
    ) {
        val url = baseUri.resolve("/api/bestilling/$referanse/oppdater-mottakere")

        val request = PutRequest(body = OppdaterMottakereRequest(mottaker, kopimottaker))

        client.put<_, Unit>(url, request)
    }

    override fun hent(bestillingReferanse: BrevbestillingReferanse): BrevbestillingResponse {
        val url = baseUri.resolve("/api/bestilling/$bestillingReferanse")
        val request = GetRequest(
            additionalHeaders = listOf(
                Header("Accept", "application/json")
            )
        )
        val response: BrevbestillingResponse = requireNotNull(
            client.get(
                uri = url, request = request, mapper = { body, _ ->
                    DefaultJsonMapper.fromJson(body)
                })
        )

        return response
    }

    override fun hentBrevForSak(saksnummer: Saksnummer, token: OidcToken): List<ForenkletBrevbestillingResponse> {
        val url = baseUri.resolve("/api/brev/sak/$saksnummer")
        return requireNotNull(
            oboClient.get(url, GetRequest(currentToken = token)) { body, _ ->
                DefaultJsonMapper.fromJson<List<ForenkletBrevbestillingResponse>>(body)
            }
        )
    }

    override fun oppdater(bestillingReferanse: BrevbestillingReferanse, brev: Brev) {
        val url = baseUri.resolve("/api/bestilling/$bestillingReferanse/oppdater")

        val request = PutRequest(body = brev)

        client.put<_, Unit>(url, request)
    }

    override fun oppdaterV3(bestillingReferanse: BrevbestillingReferanse, brevdata: BrevdataDto) {
        val url = baseUri.resolve("/api/bestilling/$bestillingReferanse/v3/oppdater")

        val request = PutRequest(body = brevdata)

        client.put<_, Unit>(url, request)
    }

    override fun oppdaterBrevmal(bestillingReferanse: BrevbestillingReferanse) {
        val url = baseUri.resolve("/api/oppdater-brevmal")

        val request = PutRequest(body = OppdaterBrevmalRequest(bestillingReferanse.brevbestillingReferanse))

        client.put<_, Unit>(url, request)
    }

    override fun forhåndsvis(
        bestillingReferanse: BrevbestillingReferanse,
        signaturer: List<SignaturGrunnlag>
    ): InputStream {

        val httpRequest = PostRequest(
            body = ForhandsvisBrevRequest(signaturer),
            additionalHeaders = listOf(
                Header("Accept", "application/json")
            )
        )

        val response: InputStream = requireNotNull(
            client.post(
                uri = baseUri.resolve("/api/bestilling/$bestillingReferanse/forhandsvis"),
                request = httpRequest,
                mapper = { body, _ ->
                    body
                })
        )
        return response
    }

    override fun forhåndsvisHtml(
        bestillingReferanse: BrevbestillingReferanse,
        signaturer: List<SignaturGrunnlag>
    ): String {

        val httpRequest = PostRequest(
            body = ForhandsvisBrevRequest(signaturer),
            additionalHeaders = listOf(
                Header("Accept", "application/json")
            )
        )

        val response: InputStream = requireNotNull(
            client.post(
                uri = baseUri.resolve("/api/bestilling/$bestillingReferanse/forhandsvis-html"),
                request = httpRequest,
                mapper = { body, _ ->
                    body
                })
        )
        return response.readAllBytes().toString(Charsets.UTF_8)
    }

    override fun brevbyggerPreview(
        bestillingReferanse: BrevbestillingReferanse,
        signaturer: List<SignaturGrunnlag>
    ): String {

        val httpRequest = PostRequest(
            body = ForhandsvisBrevRequest(signaturer),
            additionalHeaders = listOf(
                Header("Accept", "application/json")
            )
        )

        val response: InputStream = requireNotNull(
            client.post(
                uri = baseUri.resolve("/api/bestilling/$bestillingReferanse/brevbygger-preview"),
                request = httpRequest,
                mapper = { body, _ ->
                    body
                })
        )
        return response.readAllBytes().toString(Charsets.UTF_8)
    }

    override fun avbryt(bestillingReferanse: BrevbestillingReferanse) {
        val url = baseUri.resolve("/api/avbryt")

        val request = PostRequest(
            body = AvbrytBrevbestillingRequest(bestillingReferanse.brevbestillingReferanse),
            additionalHeaders = listOf(
                Header("Accept", "application/json")
            )
        )
        client.post<_, Unit>(
            uri = url,
            request = request
        )
    }

    override fun gjenoppta(bestillingReferanse: BrevbestillingReferanse) {
        val url = baseUri.resolve("/api/gjenoppta-bestilling")

        val request = PostRequest(
            body = GjenopptaBrevbestillingRequest(bestillingReferanse.brevbestillingReferanse),
            additionalHeaders = listOf(
                Header("Accept", "application/json")
            )
        )
        client.post<_, Unit>(
            uri = url,
            request = request
        )
    }

    override fun hentSignaturForhåndsvisning(
        signaturer: List<SignaturGrunnlag>,
        brukerIdent: String,
        typeBrev: TypeBrev
    ): List<Signatur> {
        val httpRequest = PostRequest(
            body = HentSignaturerRequest(brukerIdent, mapTypeBrev(typeBrev), signaturer),
            additionalHeaders = listOf(
                Header("Accept", "application/json")
            )
        )

        val response: HentSignaturerResponse = requireNotNull(
            client.post(
                uri = baseUri.resolve("/api/forhandsvis-signaturer"),
                request = httpRequest,
                mapper = { body, _ ->
                    DefaultJsonMapper.fromJson(body)
                })
        )
        return response.signaturer
    }

    override fun kanDistribuereBrev(
        brukerIdent: String,
        mottakerIdentListe: List<String>,
        brevbestillingReferanse: BrevbestillingReferanse
    ): List<MottakerDistStatus> {
        val httpRequest = PostRequest(
            body = KanDistribuereBrevRequest(brukerIdent = brukerIdent, mottakerIdentListe = mottakerIdentListe)
        )
        val response: KanDistribuereBrevReponse = requireNotNull(
            client.post(
                uri = baseUri.resolve("/api/$brevbestillingReferanse/kan-distribuere-brev"),
                request = httpRequest
            )
        )
        return response.mottakereDistStatus
    }

    override fun kanDistribuereBrevV2(
        brevbestillingReferanse: BrevbestillingReferanse,
        mottakerId: String
    ): Boolean {
        return requireNotNull(
            client.post<KanDistribuereBrevV2Request, Boolean?>(
                uri = baseUri.resolve("/api/$brevbestillingReferanse/v2/kan-distribuere-brev"),
                request = PostRequest(KanDistribuereBrevV2Request(mottakerId))
            )
        )
    }

    private fun mapTypeBrev(typeBrev: TypeBrev): Brevtype = when (typeBrev) {
        TypeBrev.VEDTAK_AVSLAG -> Brevtype.AVSLAG
        TypeBrev.VEDTAK_AVSLAG_11_4_BRUKER_UNDER_17_ÅR_9_MÅNEDER -> Brevtype.AVSLAG_UNDER_17_AAR_9_MAANEDER
        TypeBrev.VEDTAK_AVSLAG_11_5 -> Brevtype.AVSLAG_11_5
        TypeBrev.VEDTAK_INNVILGELSE -> Brevtype.INNVILGELSE
        TypeBrev.VEDTAK_UTVID_VEDTAKSLENGDE -> Brevtype.VEDTAK_UTVID_VEDTAKSLENGDE
        TypeBrev.VEDTAK_ENDRING -> Brevtype.VEDTAK_ENDRING
        TypeBrev.UTENLANDSOPPHOLD_AVSLAG -> Brevtype.UTENLANDSOPPHOLD_AVSLAG
        TypeBrev.UTENLANDSOPPHOLD_INNVILGELSE -> Brevtype.UTENLANDSOPPHOLD_INNVILGELSE
        TypeBrev.UTENLANDSOPPHOLD_DELVIS_INNVILGELSE -> Brevtype.UTENLANDSOPPHOLD_DELVIS_INNVILGELSE
        TypeBrev.UTENLANDSOPPHOLD_ENDRET_INNVILGELSE -> Brevtype.UTENLANDSOPPHOLD_ENDRET_INNVILGELSE
        TypeBrev.UTENLANDSOPPHOLD_ENDRET_AVSLAG -> Brevtype.UTENLANDSOPPHOLD_ENDRET_AVSLAG
        TypeBrev.BARNETILLEGG_SATS_REGULERING -> Brevtype.BARNETILLEGG_SATS_REGULERING
        TypeBrev.VARSEL_OM_BESTILLING -> Brevtype.VARSEL_OM_BESTILLING
        TypeBrev.FORHÅNDSVARSEL_BRUDD_AKTIVITETSPLIKT -> Brevtype.FORHÅNDSVARSEL_BRUDD_AKTIVITETSPLIKT
        TypeBrev.KLAGE_AVVIST -> Brevtype.KLAGE_AVVIST
        TypeBrev.KLAGE_OPPRETTHOLDELSE -> Brevtype.KLAGE_OPPRETTHOLDELSE
        TypeBrev.KLAGE_TRUKKET -> Brevtype.KLAGE_TRUKKET
        TypeBrev.FORHÅNDSVARSEL_KLAGE_FORMKRAV -> Brevtype.FORHÅNDSVARSEL_KLAGE_FORMKRAV
        TypeBrev.FORVALTNINGSMELDING -> Brevtype.FORVALTNINGSMELDING
        // TODO: Bytt til egen Brevtype når den finnes i aap-brev sin kontrakt. Inntil da får kant i kant-saker
        //  samme brev som før, så ingen sak blir stående om toggelen er på.
        TypeBrev.FORVALTNINGSMELDING_KANT_I_KANT -> Brevtype.FORVALTNINGSMELDING_KANT_I_KANT
        TypeBrev.VEDTAK_11_17 -> Brevtype.VEDTAK_11_17
        TypeBrev.VEDTAK_11_18 -> Brevtype.VEDTAK_11_18
        TypeBrev.VEDTAK_11_7 -> Brevtype.VEDTAK_11_7
        TypeBrev.VEDTAK_11_9 -> Brevtype.VEDTAK_11_9
        TypeBrev.VEDTAK_11_23_SJETTE_LEDD -> Brevtype.VEDTAK_11_23_SJETTE_LEDD
        TypeBrev.KLAGE_MOTTATT -> Brevtype.KLAGE_MOTTATT
        TypeBrev.VEDTAK_FORLENGELSE_UNDER_ETT_ÅR_MEDLEMSKAP -> Brevtype.VEDTAK_FORLENGELSE_UNDER_ETT_ÅR_MEDLEMSKAP
        TypeBrev.VEDTAK_FORLENGELSE_UNDER_ETT_ÅR_11_3 -> Brevtype.VEDTAK_FORLENGELSE_UNDER_ETT_ÅR_11_3
        TypeBrev.VEDTAK_FORLENGELSE_UNDER_ETT_ÅR_11_4 -> Brevtype.VEDTAK_FORLENGELSE_UNDER_ETT_ÅR_11_4
        TypeBrev.VEDTAK_FORLENGELSE_UNDER_ETT_ÅR_11_12 -> Brevtype.VEDTAK_FORLENGELSE_UNDER_ETT_ÅR_11_12
        TypeBrev.VEDTAK_FORLENGELSE_UNDER_ETT_ÅR_11_26 -> Brevtype.VEDTAK_FORLENGELSE_UNDER_ETT_ÅR_11_26
        TypeBrev.VEDTAK_FORLENGELSE_UNDER_ETT_ÅR_11_27 -> Brevtype.VEDTAK_FORLENGELSE_UNDER_ETT_ÅR_11_27
        TypeBrev.VEDTAK_11_18_OPPHØR_FULL_UFØR -> Brevtype.VEDTAK_11_18_OPPHØR_FULL_UFØR
        TypeBrev.VEDTAK_11_18_OPPHØR_DELVIS_UFØR -> Brevtype.VEDTAK_11_18_OPPHØR_DELVIS_UFØR
        TypeBrev.VEDTAK_ENDRING_DODSFALL -> Brevtype.VEDTAK_ENDRING_DODSFALL
    }

    private fun mapFaktagrunnlag(brevBehov: BrevBehov): Set<Faktagrunnlag> {
        return when (brevBehov) {
            is Innvilgelse ->
                buildSet {
                    add(Faktagrunnlag.AapFomDato(brevBehov.virkningstidspunkt))
                    add(Faktagrunnlag.SisteDagMedYtelse(brevBehov.sisteDagMedYtelse))
                    brevBehov.tilkjentYtelse?.let { add(tilkjentYtelseTilFaktagrunnlag(it)) }
                    brevBehov.grunnlagBeregning?.let { grunnlag ->
                        add(grunnlagBeregningTilFaktagrunnlag(grunnlag))
                        aarsakTidspunktVurderingTilFaktagrunnlag(grunnlag)?.let { add(it) }
                    }
                    brevBehov.sykdomsvurdering?.let { add(Faktagrunnlag.Sykdomsvurdering(it)) }
                    brevBehov.foreldreansvarVurderinger?.let { add(foreldreansvarVurderingerTilFaktaGrunnlag(it)) }
                    brevBehov.forholdTilAndreYtelser?.let { add(forholdTilAndreYtelserTilFaktagrunnlag(it)) }
                    brevBehov.yrkesskadeBeregning?.let { add(yrkesskadeBeregningTilFaktagrunnlag(it)) }
                    brevBehov.yrkesSkadeISøknadIkkeIRegister?.let { add(Faktagrunnlag.YrkesskadeISøknadIkkeIRegister(it)) }
                    brevBehov.meldepliktGrunnlag?.let { add(fritakmeldepliktTilFaktagrunnlag(it)) }
                }

            is VurderesForUføretrygd -> {
                buildSet {
                    if (brevBehov.erFørstegangsbehandling) {
                        if (brevBehov.harPeriodeMed11_6) add(Faktagrunnlag.HarPeriodeMed11_6(verdi = true))
                        if (brevBehov.harPeriodeMed11_18) add(Faktagrunnlag.HarPeriodeMed11_18(verdi = true))
                    }
                    add(Faktagrunnlag.KravdatoUføretrygd(brevBehov.kravdatoUføretrygd))
                    add(Faktagrunnlag.SisteDagMedYtelse(brevBehov.sisteDagMedYtelse))
                    brevBehov.grunnlagBeregning?.let { grunnlag ->
                        add(grunnlagBeregningTilFaktagrunnlag(grunnlag))
                        aarsakTidspunktVurderingTilFaktagrunnlag(grunnlag)?.let { add(it) }
                    }
                    brevBehov.tilkjentYtelse?.let { add(tilkjentYtelseTilFaktagrunnlag(it)) }
                }
            }

            is VurderesForUføretrygdV2 -> {
                buildSet {
                    add(Faktagrunnlag.Førstegangsbehandling(brevBehov.erFørstegangsbehandling))
                    add(Faktagrunnlag.FlerePerioderMed11_6Og11_18(brevBehov.harBådeOrdinærAapOgUføretrygd))
                    if (brevBehov.erFørstegangsbehandling) {
                        if (brevBehov.harPeriodeMed11_6) add(Faktagrunnlag.HarPeriodeMed11_6(verdi = true))
                        if (brevBehov.harPeriodeMed11_18) add(Faktagrunnlag.HarPeriodeMed11_18(verdi = true))
                    }
                    brevBehov.ordinærAAP?.let { ordinær ->
                        add(Faktagrunnlag.AapFomDato(ordinær.virkningstidspunkt))
                        add(Faktagrunnlag.SisteDagMedYtelse(ordinær.sisteDagMedYtelse))
                        ordinær.tilkjentYtelse?.let { add(tilkjentYtelseTilFaktagrunnlag(it)) }
                        ordinær.grunnlagBeregning?.let { grunnlag ->
                            add(grunnlagBeregningTilFaktagrunnlag(grunnlag))
                            aarsakTidspunktVurderingTilFaktagrunnlag(grunnlag)?.let { add(it) }
                        }
                        ordinær.sykdomsvurdering?.let { add(Faktagrunnlag.Sykdomsvurdering(it)) }
                        ordinær.foreldreansvarVurderinger?.let { add(foreldreansvarVurderingerTilFaktaGrunnlag(it)) }
                        ordinær.forholdTilAndreYtelser?.let { add(forholdTilAndreYtelserTilFaktagrunnlag(it)) }
                        ordinær.yrkesskadeBeregning?.let { add(yrkesskadeBeregningTilFaktagrunnlag(it)) }
                        ordinær.yrkesSkadeISøknadIkkeIRegister?.let {
                            add(
                                Faktagrunnlag.YrkesskadeISøknadIkkeIRegister(
                                    it
                                )
                            )
                        }
                        ordinær.meldepliktGrunnlag?.let { add(fritakmeldepliktTilFaktagrunnlag(it)) }
                    }
                    brevBehov.uføreVurdering.sisteDagMedYtelse.let { add(Faktagrunnlag.SisteDagMedYtelse(it)) }
                    brevBehov.uføreVurdering.kravdatoUføretrygd.let { add(Faktagrunnlag.KravdatoUføretrygd(it)) }
                }
            }

            is Arbeidssøker -> {
                buildSet {
                    add(Faktagrunnlag.DatoAvklartForJobbsøk(brevBehov.datoAvklartForJobbsøk))
                    add(Faktagrunnlag.SisteDagMedYtelse(brevBehov.sisteDagMedYtelse))
                    brevBehov.tilkjentYtelse?.let { add(tilkjentYtelseTilFaktagrunnlag(it)) }
                }
            }

            is AvslagBrev.Avslag -> buildSet {
                brevBehov.sykdomsvurdering?.let {
                    add(Faktagrunnlag.Sykdomsvurdering(it))
                }
                brevBehov.avslagsårsak
                    ?.let(::avslagsårsakTilFaktagrunnlag)
                    ?.let { add(it) }
            }

            is AvslagBrev.AvslagSykdomsvilkåret -> buildSet {
                brevBehov.sykdomsvurdering?.let {
                    add(Faktagrunnlag.Sykdomsvurdering(it))
                }
                brevBehov.yrkesSkadeISøknadIkkeIRegister?.let {
                    add(Faktagrunnlag.YrkesskadeISøknadIkkeIRegister(it))
                }
            }

            is AvslagBrev -> buildSet {
                brevBehov.sykdomsvurdering?.let {
                    add(Faktagrunnlag.Sykdomsvurdering(it))
                }
            }

            is UtvidVedtakslengde -> {
                buildSet {
                    add(
                        Faktagrunnlag.UtvidetAapFomDato(brevBehov.utvidetAapFomDato)
                    )
                    add(
                        Faktagrunnlag.SisteDagMedYtelse(brevBehov.sisteDagMedYtelse)
                    )
                    brevBehov.tilkjentYtelse?.let { add(tilkjentYtelseTilFaktagrunnlag(it)) }
                }
            }

            is Vedtak11_18OpphørFullUfør -> {
                buildSet {
                    add(
                        Faktagrunnlag.InnvilgetUføretrygd(brevBehov.virkningstidspunkt)
                    )
                }
            }

            is Vedtak11_18OpphørDelvisUfør -> {
                buildSet {
                    add(
                        Faktagrunnlag.InnvilgetUføretrygd(brevBehov.virkningstidspunkt)
                    )
                }
            }

            is VedtakEndringDødsfall ->
                setOf(Faktagrunnlag.Dødsfall(brevBehov.dødsdato, brevBehov.navn))

            is VedtakUtenlandsopphold -> {
                val søknadsdato = brevBehov.søknadMottattDato
                val opphold = brevBehov.søkteOpphold.singleOrNull()

                if (søknadsdato == null || opphold == null) {
                    emptySet()
                } else {
                    setOf(
                        Faktagrunnlag.SøknadUtenlandsopphold(
                            søknadsdato = søknadsdato,
                            fraOgMed = opphold.fom,
                            tilOgMed = opphold.tom,
                            land = opphold.land
                        )
                    )
                }
            }

            is KlageOpprettholdelse -> setOf(
                Faktagrunnlag.Klage(
                    påklagetVedtaksdato = brevBehov.påklagetVedtaksdato,
                    klagedato = brevBehov.klagedato,
                    nayVurdering = brevBehov.begrunnelseNay,
                    navKontorVurdering = brevBehov.begrunnelseNavKontor
                )
            )

            else -> emptySet()
        }
    }

    private fun tilkjentYtelseTilFaktagrunnlag(tilkjentYtelse: TilkjentYtelse): Faktagrunnlag {
        return Faktagrunnlag.TilkjentYtelse(
            dagsats = tilkjentYtelse.dagsats.verdi,
            gradertDagsats = tilkjentYtelse.gradertDagsats.verdi,
            barnetilleggSats = tilkjentYtelse.barnetilleggsats.verdi,
            gradertBarnetillegg = tilkjentYtelse.gradertBarnetillegg.verdi,
            gradertDagsatsInkludertBarnetillegg = tilkjentYtelse.gradertDagsatsInkludertBarnetillegg.verdi,
            barnetillegg = tilkjentYtelse.barnetillegg.verdi,
            antallBarn = tilkjentYtelse.antallBarn,
            minsteÅrligYtelse = tilkjentYtelse.minsteÅrligYtelse.heltallverdi(),
            minsteÅrligYtelseUnder25 = tilkjentYtelse.minsteÅrligYtelseUnder25.heltallverdi(),
            årligYtelse = tilkjentYtelse.årligYtelse.heltallverdi()
        )
    }

    private fun yrkesskadeBeregningTilFaktagrunnlag(yrkesskadeBeregning: YrkesskadeBeregningBrev): Faktagrunnlag.YrkesskadeBeregning {
        return Faktagrunnlag.YrkesskadeBeregning(
            yrkesskader = yrkesskadeBeregning.yrkesskader.map {
                Faktagrunnlag.YrkesskadeBeregning.Yrkesskade(
                    yrkesskadedato = it.yrkesskadedato,
                    arbeidsinntektPaaSkadetidspunktet = it.arbeidsinntektPaaSkadetidspunktet,
                    relevantForArbeidsevne = it.relevantForArbeidsevne,
                    diagnose = it.diagnose,
                )
            },
            andelAvNedsettelseSomSkyldesYrkesskade = yrkesskadeBeregning.andelAvNedsettelseSomSkyldesYrkesskade,
        )
    }

    private fun fritakmeldepliktTilFaktagrunnlag(
        meldepliktGrunnlag: MeldepliktGrunnlag
    ): Faktagrunnlag.FritakMeldepliktGrunnlag {
        return Faktagrunnlag.FritakMeldepliktGrunnlag(
            fritakMeldepliktGrunnlag = meldepliktGrunnlag.vurderinger.map { vurdering ->
                Faktagrunnlag.FritakMeldepliktGrunnlag.FritakMeldepliktVurdering(
                    harFritak = vurdering.harFritak,
                    fraDato = vurdering.fom,
                    tilDato = vurdering.tom,
                )
            }
        )
    }

    private fun foreldreansvarVurderingerTilFaktaGrunnlag(foreldreansvarVurderinger: List<VurderingAvForeldreAnsvar>): Faktagrunnlag.BarnUtenBarnetillegg {
        return Faktagrunnlag.BarnUtenBarnetillegg(
            foreldreansvarVurderinger.map { vurdering ->
                Faktagrunnlag.BarnUtenBarnetillegg.Barn(
                    harForeldreAnsvar = vurdering.harForeldreAnsvar,
                    begrunnelse = vurdering.begrunnelse,
                    erFosterforelder = vurdering.erFosterForelder,
                )
            }
        )
    }


    private fun grunnlagBeregningTilFaktagrunnlag(grunnlagBeregning: GrunnlagBeregning): Faktagrunnlag.GrunnlagBeregning {
        return Faktagrunnlag.GrunnlagBeregning(
            beregningstidspunkt = grunnlagBeregning.beregningstidspunkt,
            beregningsgrunnlag = grunnlagBeregning.beregningsgrunnlag?.verdi,
            inntekterPerÅr = grunnlagBeregning.inntekterPerÅr.map {
                Faktagrunnlag.GrunnlagBeregning.InntektPerÅr(it.år, it.inntekt)
            },
            beregningsutfallKategori = grunnlagBeregning.tilKontrakt(),
        )

    }

    private fun GrunnlagBeregning.tilKontrakt(): Faktagrunnlag.GrunnlagBeregning.BeregningsutfallKategori? =
        when (beregningsutfallKategori) {
            GrunnlagBeregning.BeregningsutfallKategori.SISTE_AAR -> Faktagrunnlag.GrunnlagBeregning.BeregningsutfallKategori.SISTE_AAR
            GrunnlagBeregning.BeregningsutfallKategori.GJENNOMSNITT -> Faktagrunnlag.GrunnlagBeregning.BeregningsutfallKategori.GJENNOMSNITT
            GrunnlagBeregning.BeregningsutfallKategori.MINSTESATS_OVER_25 -> Faktagrunnlag.GrunnlagBeregning.BeregningsutfallKategori.MINSTESATS_OVER_25
            GrunnlagBeregning.BeregningsutfallKategori.MINSTESATS_UNDER_25 -> Faktagrunnlag.GrunnlagBeregning.BeregningsutfallKategori.MINSTESATS_UNDER_25
            GrunnlagBeregning.BeregningsutfallKategori.INNTEKT_OVER_6G -> Faktagrunnlag.GrunnlagBeregning.BeregningsutfallKategori.INNTEKT_OVER_6G
            null -> null
        }

    private fun forholdTilAndreYtelserTilFaktagrunnlag(forholdTilAndreYtelser: ForholdTilAndreYtelser): Faktagrunnlag {
        return Faktagrunnlag.ForholdTilAndreYtelser(
            fradragAndreYtelser = forholdTilAndreYtelser.fradragAndreYtelser.map { periode ->
                Faktagrunnlag.ForholdTilAndreYtelser.FradragYtelse(
                    ytelseNavn = periode.ytelseNavn,
                    fraOgMed = periode.fraOgMed,
                    tilOgMed = periode.tilOgMed,
                )
            },
            reduksjonArbeidsgiver = forholdTilAndreYtelser.reduksjonArbeidsgiver.map { periode ->
                Faktagrunnlag.ForholdTilAndreYtelser.ReduksjonArbeidsgiver(
                    fraOgMed = periode.fraOgMed,
                    tilOgMed = periode.tilOgMed,
                )
            },
            refusjonskravTjenestepensjon = forholdTilAndreYtelser.refusjonskravTjenestepensjon?.let { tp ->
                Faktagrunnlag.ForholdTilAndreYtelser.RefusjonskravTjenestepensjon(
                    skalEtterbetalingHoldesIgjen = tp.skalEtterbetalingHoldesIgjen,
                    fraOgMed = tp.fraOgMed,
                    tilOgMed = tp.tilOgMed,
                )
            },
            refusjonskravNavkontor = forholdTilAndreYtelser.refusjonskravNavKontor?.let { refusjonskrav ->
                Faktagrunnlag.ForholdTilAndreYtelser.RefusjonskravNavkontor(
                    fraOgMed = refusjonskrav.fraOgMed,
                    tilOgMed = refusjonskrav.tilOgMed,
                )
            },
            samordningAndreYtelser = forholdTilAndreYtelser.samordningAndreYtelser.map { samordning ->
                Faktagrunnlag.ForholdTilAndreYtelser.SamordningYtelse(
                    ytelseNavn = samordning.ytelseNavn,
                    gradering = samordning.gradering,
                    fraOgMed = samordning.fraOgMed,
                    tilOgMed = samordning.tilOgMed,
                )
            },
            samordningBarnepensjon = forholdTilAndreYtelser.samordningBarnepensjon.map { bp ->
                Faktagrunnlag.ForholdTilAndreYtelser.SamordningBarnepensjon(
                    fraOgMed = bp.fraOgMed,
                    tilOgMed = bp.tilOgMed,
                    månedsats = bp.månedsats,
                )
            },
            samordningUføre = forholdTilAndreYtelser.samordningUføre.map { uføre ->
                Faktagrunnlag.ForholdTilAndreYtelser.SamordningUføre(
                    virkningstidspunkt = uføre.virkningstidspunkt,
                    uføregradProsent = uføre.uføregradProsent,
                )
            },
            sykestipend = forholdTilAndreYtelser.sykestipend.map { s ->
                Faktagrunnlag.ForholdTilAndreYtelser.Sykestipend(
                    fraOgMed = s.fraOgMed,
                    tilOgMed = s.tilOgMed,
                )
            },
        )
    }

    private fun aarsakTidspunktVurderingTilFaktagrunnlag(
        grunnlag: GrunnlagBeregning
    ): Faktagrunnlag.AarsakTidspunktVurdering? {
        val aarsakBeregningsTidspunktVurdering = grunnlag.årsakBeregningstidspunkt.tilKontrakt()
        val aarsakYtterligereNedsattTidspunktVurdering = grunnlag.årsakYtterligereNedsattTidspunkt.tilKontrakt()

        if (aarsakBeregningsTidspunktVurdering == null && aarsakYtterligereNedsattTidspunktVurdering == null) {
            return null
        }

        return Faktagrunnlag.AarsakTidspunktVurdering(
            aarsakBeregningsTidspunktVurdering = aarsakBeregningsTidspunktVurdering,
            aarsakYtterligereNedsattTidspunktVurdering = aarsakYtterligereNedsattTidspunktVurdering,
        )
    }

    private fun ÅrsakBeregningstidspunkt?.tilKontrakt():
            Faktagrunnlag.AarsakTidspunktVurdering.AarsakBeregningstidspunkt? =
        when (this) {
            ÅrsakBeregningstidspunkt.SYKEMELDINGSDATO -> Faktagrunnlag.AarsakTidspunktVurdering.AarsakBeregningstidspunkt.SYKEMELDINGSDATO
            ÅrsakBeregningstidspunkt.KRAVDATO -> Faktagrunnlag.AarsakTidspunktVurdering.AarsakBeregningstidspunkt.KRAVDATO
            ÅrsakBeregningstidspunkt.DATO_PAA_LEGEERKLÆRING -> Faktagrunnlag.AarsakTidspunktVurdering.AarsakBeregningstidspunkt.DATO_PAA_LEGEERKLAERING
            ÅrsakBeregningstidspunkt.HENVIST_TIL_BEHANDLING -> Faktagrunnlag.AarsakTidspunktVurdering.AarsakBeregningstidspunkt.HENVIST_TIL_BEHANDLING
            ÅrsakBeregningstidspunkt.SEKSTEN_ÅR_SOM_BEREGNINGSTIDSPUNKT -> Faktagrunnlag.AarsakTidspunktVurdering.AarsakBeregningstidspunkt.SEKSTEN_AAR_SOM_BEREGNINGSTIDSPUNKT
            ÅrsakBeregningstidspunkt.ANNET, ÅrsakBeregningstidspunkt.UFØRETIDSPUNKT, null -> null
        }

    private fun ÅrsakYtterligereNedsatt?.tilKontrakt():
            Faktagrunnlag.AarsakTidspunktVurdering.AarsakYtterligereNedsatt? =
        when (this) {
            ÅrsakYtterligereNedsatt.UFØRETIDSPUNKT -> Faktagrunnlag.AarsakTidspunktVurdering.AarsakYtterligereNedsatt.UFOERETIDSPUNKT
            ÅrsakYtterligereNedsatt.YTTERLIGERE_NEDSATT -> Faktagrunnlag.AarsakTidspunktVurdering.AarsakYtterligereNedsatt.YTTERLIGERE_NEDSATT
            ÅrsakYtterligereNedsatt.ØKT_UFØREGRAD -> Faktagrunnlag.AarsakTidspunktVurdering.AarsakYtterligereNedsatt.OKT_UFOEREGRAD
            ÅrsakYtterligereNedsatt.IKKE_BETYDNING_IKKE_RELEVANT -> Faktagrunnlag.AarsakTidspunktVurdering.AarsakYtterligereNedsatt.IKKE_BETYDNING_IKKE_RELEVANT
            ÅrsakYtterligereNedsatt.SYKEMELDINGSDATO,
            ÅrsakYtterligereNedsatt.KRAVDATO,
            ÅrsakYtterligereNedsatt.DATO_PAA_LEGEERKLÆRING,
            ÅrsakYtterligereNedsatt.HENVIST_TIL_BEHANDLING -> null

            ÅrsakYtterligereNedsatt.ANNET, null -> null
        }

    private fun avslagsårsakTilFaktagrunnlag(
        avslagsårsak: Avslagsårsak?,
    ): Faktagrunnlag.AvslagAarsak? =
        when (avslagsårsak) {
            Avslagsårsak.IKKE_MEDLEM_FORUTGÅENDE ->
                Faktagrunnlag.AvslagAarsak(Faktagrunnlag.AvslagsHjemmel.AVSLAG_11_2)

            Avslagsårsak.IKKE_OPPFYLT_OPPHOLDSKRAV_EØS,
            Avslagsårsak.BRUDD_PÅ_OPPHOLDSKRAV_STANS,
            Avslagsårsak.BRUDD_PÅ_OPPHOLDSKRAV_OPPHØR ->
                Faktagrunnlag.AvslagAarsak(Faktagrunnlag.AvslagsHjemmel.AVSLAG_11_3)

            Avslagsårsak.BRUKER_UNDER_18,
            Avslagsårsak.BRUKER_OVER_67,
            Avslagsårsak.HAR_RETT_TIL_FULLT_UTTAK_ALDERSPENSJON ->
                Faktagrunnlag.AvslagAarsak(Faktagrunnlag.AvslagsHjemmel.AVSLAG_11_4)

            else -> null
        }

}
