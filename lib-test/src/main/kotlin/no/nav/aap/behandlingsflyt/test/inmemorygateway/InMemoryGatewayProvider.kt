package no.nav.aap.behandlingsflyt.test.inmemorygateway

import no.nav.aap.behandlingsflyt.flyt.testutil.FakeBrevbestillingGateway
import no.nav.aap.behandlingsflyt.help.FakePdlGateway
import no.nav.aap.behandlingsflyt.test.AlleAvskruddUnleash
import no.nav.aap.behandlingsflyt.test.DummyBehandlingHendelseServiceFactory
import no.nav.aap.behandlingsflyt.test.FakeAnsattInfoGateway
import no.nav.aap.behandlingsflyt.test.FakeApiInternGateway
import no.nav.aap.behandlingsflyt.test.FakeArenaOppslagGateway
import no.nav.aap.behandlingsflyt.test.FakeDokarkivGateway
import no.nav.aap.behandlingsflyt.test.FakeEnhetGateway
import no.nav.aap.behandlingsflyt.test.FakeMeldekortGateway
import no.nav.aap.behandlingsflyt.test.FakeOppgavestyringGateway
import no.nav.aap.behandlingsflyt.test.FakePdfGeneratorGateway
import no.nav.aap.behandlingsflyt.test.FakeUtbetalingGateway
import no.nav.aap.behandlingsflyt.test.minimalGatewayProvider
import no.nav.aap.behandlingsflyt.unleash.UnleashGateway
import no.nav.aap.komponenter.gateway.GatewayProvider
import no.nav.aap.komponenter.gateway.GatewayRegistry
import kotlin.reflect.KClass

/** Bruker bare fakes som ikke trenger en HTTP-testserver. */
fun inMemoryGatewayProvider(
    unleashGateway: KClass<out UnleashGateway> = AlleAvskruddUnleash::class,
    utvidelser: GatewayRegistry.() -> Unit = {}
): GatewayProvider = minimalGatewayProvider(unleashGateway) {
    register<FakeAnsattInfoGateway>()
    register<FakeApiInternGateway>()
    register<FakeArenaOppslagGateway>()
    register<FakeBrevbestillingGateway>()
    register<FakeDokarkivGateway>()
    register<FakeEnhetGateway>()
    register<FakeMeldekortGateway>()
    register<FakeOppgavestyringGateway>()
    register<FakePdfGeneratorGateway>()
    register<FakePdlGateway>()
    register<FakePersoninfoGateway>()
    register<FakeTilgangGateway>()
    register<FakeUtbetalingGateway>()
    register<FakeEregGateway>()
    register<DummyBehandlingHendelseServiceFactory>()
    utvidelser()
}
