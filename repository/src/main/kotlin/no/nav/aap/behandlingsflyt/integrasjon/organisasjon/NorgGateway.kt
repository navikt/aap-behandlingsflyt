package no.nav.aap.behandlingsflyt.integrasjon.organisasjon

import com.github.benmanes.caffeine.cache.Caffeine
import io.micrometer.core.instrument.binder.cache.CaffeineCacheMetrics
import no.nav.aap.behandlingsflyt.behandling.ansattinfo.Enhet
import no.nav.aap.behandlingsflyt.behandling.ansattinfo.EnhetGateway
import no.nav.aap.behandlingsflyt.behandling.ansattinfo.EnhetsType
import no.nav.aap.behandlingsflyt.prometheus
import no.nav.aap.komponenter.config.requiredConfigForKey
import no.nav.aap.komponenter.gateway.Factory
import no.nav.aap.komponenter.httpklient.httpclient.ClientConfig
import no.nav.aap.komponenter.httpklient.httpclient.Header
import no.nav.aap.komponenter.httpklient.httpclient.RestClient
import no.nav.aap.komponenter.httpklient.httpclient.request.GetRequest
import no.nav.aap.komponenter.httpklient.httpclient.tokenprovider.NoTokenTokenProvider
import no.nav.aap.komponenter.json.DefaultJsonMapper
import java.net.URI
import java.time.Duration

class NorgGateway : EnhetGateway {
    private val baseUri = URI.create(requiredConfigForKey("INTEGRASJON_NORG_URL"))
    private val client =
        RestClient.withDefaultResponseHandler(
            config = ClientConfig(),
            tokenProvider = NoTokenTokenProvider(),
            prometheus = prometheus
        )

    companion object : Factory<EnhetGateway> {
        override fun konstruer(): EnhetGateway = NorgGateway()

        private val enhetCache = Caffeine.newBuilder()
            .maximumSize(1000)
            .expireAfterWrite(Duration.ofHours(6))
            .recordStats()
            .build<String, Enhet>()

        init {
            CaffeineCacheMetrics.monitor(prometheus, enhetCache, "norg_enhet")
        }
    }

    override fun hentEnhet(enhetsnummer: String): Enhet = enhetCache.get(enhetsnummer) { hentEnhetFraNorg(it) }

    private fun hentEnhetFraNorg(enhetsnummer: String): Enhet {
        val uriWithParams = URI.create("$baseUri/norg2/api/v1/enhet/$enhetsnummer")

        val httpRequest =
            GetRequest(
                additionalHeaders =
                    listOf(
                        Header("Accept", "application/json")
                    )
            )

        val response: NorgEnhet =
            checkNotNull(
                client.get(uri = uriWithParams, request = httpRequest, mapper = { body, _ ->
                    DefaultJsonMapper.fromJson(body)
                })
            ) {
                "Fant ikke enhet $enhetsnummer i Norg"
            }


        return response.tilEnhet()
    }

    override fun hentAlleEnheter(): List<Enhet> {
        val uriWithParams = URI.create("$baseUri/norg2/api/v1/enhet?enhetStatusListe=AKTIV")

        val httpRequest =
            GetRequest(
                additionalHeaders =
                    listOf(
                        Header("Accept", "application/json")
                    )
            )

        val response: List<NorgEnhet> =
            checkNotNull(
                client.get(uri = uriWithParams, request = httpRequest, mapper = { body, _ ->
                    DefaultJsonMapper.fromJson<List<NorgEnhet>>(body)
                })
            )
        return response.tilEnhetListe()
    }

    private fun NorgEnhet.tilEnhet(): Enhet =
        Enhet(
            enhetsNummer = enhetNr,
            navn = navn,
            type =
                when (type) {
                    "LOKAL" -> EnhetsType.LOKAL
                    "YTA" -> EnhetsType.ARBEID_OG_YTELSE
                    "FYLKE" -> EnhetsType.FYLKE
                    else -> EnhetsType.ANNET
                }
        )


    private fun List<NorgEnhet>.tilEnhetListe(): List<Enhet> =
        this.map { it.tilEnhet() }
}