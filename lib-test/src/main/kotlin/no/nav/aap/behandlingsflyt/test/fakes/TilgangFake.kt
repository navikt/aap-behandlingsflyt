package no.nav.aap.behandlingsflyt.test.fakes

import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import no.nav.aap.tilgang.BehandlingTilgangRequest
import no.nav.aap.tilgang.JournalpostTilgangRequest
import no.nav.aap.tilgang.Operasjon
import no.nav.aap.tilgang.PersonTilgangRequest
import no.nav.aap.tilgang.SakTilgangRequest
import no.nav.aap.tilgang.TilgangResponse
import java.util.concurrent.ConcurrentHashMap

class TilgangFake : FakeServer() {
    val behandlingstilganger = ConcurrentHashMap<String, TilgangResponse>()
    val behandlingsforespørsler = ConcurrentHashMap<String, BehandlingTilgangRequest>()
    override val server = embeddedServer(Netty, port = 0, module = module())
    override fun start() { server.start() }

    private fun module(): Application.() -> Unit = {
        installerContentNegotiation()
        installerStatusPages("TILGANG")
        routing {
            post("/tilgang/sak") {
                call.receive<SakTilgangRequest>()
                call.respond(TilgangResponse(true))
            }
            post("/tilgang/behandling") {
                val forespørsel = call.receive<BehandlingTilgangRequest>()
                val referanse = forespørsel.behandlingsreferanse.toString()
                behandlingsforespørsler[referanse] = forespørsel
                call.respond(
                    behandlingstilganger[referanse] ?: TilgangResponse(
                        true,
                        tilgangIKontekst = mapOf(Operasjon.SAKSBEHANDLE to true)
                    )
                )
            }
            post("/tilgang/journalpost") {
                call.receive<JournalpostTilgangRequest>()
                call.respond(TilgangResponse(true))
            }
            post("/tilgang/person") {
                call.receive<PersonTilgangRequest>()
                call.respond(TilgangResponse(true))
            }
        }
    }
}
