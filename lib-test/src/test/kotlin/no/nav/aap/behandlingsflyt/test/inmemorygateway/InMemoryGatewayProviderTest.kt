package no.nav.aap.behandlingsflyt.test.inmemorygateway

import no.nav.aap.behandlingsflyt.behandling.ansattinfo.AnsattInfoGateway
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.PersoninfoGateway
import no.nav.aap.behandlingsflyt.test.FakeAnsattInfoGateway
import no.nav.aap.behandlingsflyt.test.LokalUnleash
import no.nav.aap.behandlingsflyt.unleash.UnleashGateway
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class InMemoryGatewayProviderTest {
    @Test
    fun `Henter fakes via gatewaygrensesnittene uten testserver`() {
        val gatewayProvider = inMemoryGatewayProvider()

        assertThat(gatewayProvider.provide<AnsattInfoGateway>()).isInstanceOf(FakeAnsattInfoGateway::class.java)
        assertThat(gatewayProvider.provide<PersoninfoGateway>()).isSameAs(FakePersoninfoGateway)
    }

    @Test
    fun `Kan velge en annen Unleash-fake`() {
        val gatewayProvider = inMemoryGatewayProvider(unleashGateway = LokalUnleash::class)

        assertThat(gatewayProvider.provide<UnleashGateway>()).isSameAs(LokalUnleash)
    }
}
