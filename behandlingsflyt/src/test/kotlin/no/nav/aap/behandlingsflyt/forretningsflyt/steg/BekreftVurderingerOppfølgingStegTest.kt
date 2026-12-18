package no.nav.aap.behandlingsflyt.forretningsflyt.steg

import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.AvklaringsbehovService
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løser.ÅrsakTilSettPåVent
import no.nav.aap.behandlingsflyt.behandling.mellomlagring.MellomlagretVurderingService
import no.nav.aap.behandlingsflyt.help.flytKontekstMedPerioder
import no.nav.aap.behandlingsflyt.help.opprettInMemorySakOgBehandling
import no.nav.aap.behandlingsflyt.integrasjon.createGatewayProvider
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.kontrakt.steg.StegType
import no.nav.aap.behandlingsflyt.test.AlleAvskruddUnleash
import no.nav.aap.behandlingsflyt.test.FakeTidligereVurderinger
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryAvklaringsbehovRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.inMemoryRepositoryProvider
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Bruker
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate

class BekreftVurderingerOppfølgingStegTest {

    @Test
    fun `ventebehov avsluttet i et sykdomssteg skal ikke kreve bekreftelse av vurderinger`() {
        val periode = Periode(LocalDate.now(), LocalDate.now().plusYears(1))
        val behandling = opprettInMemorySakOgBehandling(periode.fom).second
        val avklaringsbehovene = InMemoryAvklaringsbehovRepository.hentAvklaringsbehovene(behandling.id)

        avklaringsbehovene.leggTil(
            Definisjon.MANUELT_SATT_PÅ_VENT,
            funnetISteg = StegType.VURDER_SYKEPENGEERSTATNING,
            perioderSomIkkeErTilstrekkeligVurdert = null,
            perioderVedtaketBehøverVurdering = null,
            perioderVilkåretErRelevant = null,
            frist = LocalDate.now().plusWeeks(3),
            grunn = ÅrsakTilSettPåVent.VENTER_PÅ_OPPLYSNINGER,
            bruker = Bruker("NASJONAL")
        )
        avklaringsbehovene.løsAvklaringsbehov(Definisjon.MANUELT_SATT_PÅ_VENT, "Tatt av vent", Bruker("NASJONAL"))

        val steg = BekreftVurderingerOppfølgingSteg(
            avklaringsbehovRepository = InMemoryAvklaringsbehovRepository,
            avklaringsbehovService = AvklaringsbehovService(
                inMemoryRepositoryProvider,
                createGatewayProvider { register<AlleAvskruddUnleash>() }
            ),
            tidligereVurderinger = FakeTidligereVurderinger(),
            mellomlagretVurderingService = MellomlagretVurderingService(inMemoryRepositoryProvider)
        )
        steg.utfør(flytKontekstMedPerioder { this.behandling = behandling })

        assertThat(
            InMemoryAvklaringsbehovRepository.hentAvklaringsbehovene(behandling.id)
                .hentBehovForDefinisjon(Definisjon.BEKREFT_VURDERINGER_OPPFØLGING)
        ).isNull()
    }
}
