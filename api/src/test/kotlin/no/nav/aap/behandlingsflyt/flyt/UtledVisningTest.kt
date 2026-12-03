package no.nav.aap.behandlingsflyt.flyt

import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.Avklaringsbehovene
import no.nav.aap.behandlingsflyt.flyt.flate.visning.ProsesseringStatus
import no.nav.aap.behandlingsflyt.forretningsflyt.behandlingstyper.Utenlandsopphold
import no.nav.aap.behandlingsflyt.kontrakt.behandling.Status
import no.nav.aap.behandlingsflyt.kontrakt.behandling.TypeBehandling
import no.nav.aap.behandlingsflyt.kontrakt.steg.StegType
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.test.AlleAvskruddUnleash
import no.nav.aap.behandlingsflyt.test.FakeUnleashBaseWithDefaultDisabled
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryAvklaringsbehovRepository
import no.nav.aap.behandlingsflyt.unleash.UnleashGateway
import no.nav.aap.komponenter.verdityper.Bruker
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import kotlin.random.Random

class UtledVisningTest {

    @ParameterizedTest
    @MethodSource("unleash")
    fun `saksbehandlerkort er låst når utenlandsopphold er vedtatt og står i brevsteget`(unleash: UnleashGateway) {
        val visning = utledVisningForUtenlandsopphold(StegType.BREV, Status.IVERKSETTES, unleash)

        assertThat(visning.saksbehandlerReadOnly).isTrue
    }

    @ParameterizedTest
    @MethodSource("unleash")
    fun `saksbehandlerkort er åpent når utenlandsopphold utredes`(unleash: UnleashGateway) {
        val visning = utledVisningForUtenlandsopphold(StegType.VURDER_SØKNAD_UTENLANDSOPPHOLD, Status.UTREDES, unleash)

        assertThat(visning.saksbehandlerReadOnly).isFalse
    }

    private fun utledVisningForUtenlandsopphold(aktivtSteg: StegType, status: Status, unleash: UnleashGateway) =
        utledVisning(
            aktivtSteg = aktivtSteg,
            flyt = Utenlandsopphold.flyt(),
            avklaringsbehovene = Avklaringsbehovene(InMemoryAvklaringsbehovRepository, BehandlingId(Random.nextLong())),
            status = ProsesseringStatus.FERDIG,
            typeBehandling = TypeBehandling.Utenlandsopphold,
            bruker = Bruker("Z123456"),
            behandlingStatus = status,
            unleashGateway = unleash,
            resultatKode = null,
        )

    companion object {
        @JvmStatic
        fun unleash(): List<UnleashGateway> = listOf(
            AlleAvskruddUnleash,
            object : FakeUnleashBaseWithDefaultDisabled(enabledFlags = emptyList()) {},
        )
    }
}
