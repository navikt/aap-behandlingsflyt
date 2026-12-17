package no.nav.aap.behandlingsflyt.faktagrunnlag

import no.nav.aap.behandlingsflyt.help.opprettInMemorySak
import no.nav.aap.behandlingsflyt.help.opprettInMemorySakOgBehandling
import no.nav.aap.behandlingsflyt.integrasjon.createGatewayProvider
import no.nav.aap.behandlingsflyt.kontrakt.behandling.Status
import no.nav.aap.behandlingsflyt.kontrakt.behandling.TypeBehandling
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.Behandling
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingRepository
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingService
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.VurderingsbehovMedPeriode
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.VurderingsbehovOgÅrsak
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.ÅrsakTilOpprettelse
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.Vurderingsbehov
import no.nav.aap.behandlingsflyt.test.AlleAvskruddUnleash
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.inMemoryRepositoryProvider
import no.nav.aap.behandlingsflyt.test.januar
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import kotlin.test.Test

class BehandlingServiceTest {
    private val gatewayProvider = createGatewayProvider { register<AlleAvskruddUnleash>() }

    @Test
    fun `gjenbruker åpen behandling hvis vi prøver å opprette enda en ny behandling etter et meldekort`() {

        val behandlingService = BehandlingService(inMemoryRepositoryProvider, gatewayProvider)
        val behandlingRepository = inMemoryRepositoryProvider.provide<BehandlingRepository>()
        val sak = opprettInMemorySak(1 januar 2020)

        /* Førstegangsbehandling */
        behandlingService.finnEllerOpprettBehandling(
            sak.id,
            VurderingsbehovOgÅrsak(
                listOf(VurderingsbehovMedPeriode(Vurderingsbehov.MOTTATT_SØKNAD)),
                ÅrsakTilOpprettelse.SØKNAD,
            )
        ).åpenBehandling!!.also {
            behandlingRepository.oppdaterBehandlingStatus(it.id, Status.AVSLUTTET)
        }

        /* Åpen revurdering */
        behandlingService.finnEllerOpprettBehandling(
            sak.id,
            VurderingsbehovOgÅrsak(
                listOf(VurderingsbehovMedPeriode(Vurderingsbehov.REVURDER_SAMORDNING)),
                ÅrsakTilOpprettelse.MANUELL_OPPRETTELSE,
            )
        )

        /* Send inn meldekort */
        val meldekortbehandling = (behandlingService.finnEllerOpprettBehandling(
            sak.id,
            VurderingsbehovOgÅrsak(
                listOf(VurderingsbehovMedPeriode(Vurderingsbehov.MOTTATT_MELDEKORT)),
                ÅrsakTilOpprettelse.MELDEKORT,
            )
        ) as BehandlingService.MåBehandlesAtomært).nyBehandling
        behandlingRepository.oppdaterBehandlingStatus(meldekortbehandling.id, Status.AVSLUTTET)

        /* Forsøk å opprett en til revurdering (f.eks. nye opplysninger fra register). */
        behandlingService.finnEllerOpprettBehandling(
            sak.id,
            VurderingsbehovOgÅrsak(
                listOf(VurderingsbehovMedPeriode(Vurderingsbehov.INSTITUSJONSOPPHOLD)),
                ÅrsakTilOpprettelse.ENDRING_I_REGISTERDATA,
            )
        )

        val behandlinger = behandlingRepository.hentAlleFor(sak.id)
        assertThat(behandlinger)
            .hasSize(3)

    }

    @Test
    fun `søknad om opphold i utlandet gir egen behandlingskjede uavhengig av ytelsesbehandlingen`() {
        val behandlingService = BehandlingService(inMemoryRepositoryProvider, gatewayProvider)
        val behandlingRepository = inMemoryRepositoryProvider.provide<BehandlingRepository>()
        val sak = opprettInMemorySak(1 januar 2020)

        val utenlandsopphold = VurderingsbehovOgÅrsak(
            listOf(VurderingsbehovMedPeriode(Vurderingsbehov.SØKNAD_UTENLANDSOPPHOLD)),
            ÅrsakTilOpprettelse.SØKNAD_UTENLANDSOPPHOLD,
        )

        val førstegangsbehandling = behandlingService.finnEllerOpprettBehandling(
            sak.id,
            VurderingsbehovOgÅrsak(
                listOf(VurderingsbehovMedPeriode(Vurderingsbehov.MOTTATT_SØKNAD)),
                ÅrsakTilOpprettelse.SØKNAD,
            )
        ).åpenBehandling!!

        val første = behandlingService.finnEllerOpprettBehandling(sak.id, utenlandsopphold).åpenBehandling!!
        assertThat(første.typeBehandling()).isEqualTo(TypeBehandling.Utenlandsopphold)
        assertThat(første.forrigeBehandlingId).isNull()
        assertThatThrownBy { behandlingService.finnEllerOpprettBehandling(sak.id, utenlandsopphold) }
            .isInstanceOf(IllegalStateException::class.java)

        behandlingRepository.oppdaterBehandlingStatus(første.id, Status.AVSLUTTET)
        val andre = behandlingService.finnEllerOpprettBehandling(sak.id, utenlandsopphold).åpenBehandling!!

        assertThat(andre.forrigeBehandlingId).isEqualTo(første.id)
        assertThat(behandlingRepository.hent(førstegangsbehandling.id).vurderingsbehov().map { it.type })
            .doesNotContain(Vurderingsbehov.SØKNAD_UTENLANDSOPPHOLD)
    }

    @Test
    fun `revurdering etter avslag regnes som førstegangsbehandling`() {
        val behandlingService = BehandlingService(inMemoryRepositoryProvider, gatewayProvider)
        val revurdering = opprettRevurderingEtterAvslag(
            ÅrsakTilOpprettelse.MANUELL_OPPRETTELSE,
            Vurderingsbehov.REVURDER_SAMORDNING
        )

        assertThat(behandlingService.utledFaktiskBehandlingstype(revurdering.id))
            .isEqualTo(TypeBehandling.Førstegangsbehandling)
    }

    @Test
    fun `behandling opprettet ved Arena-migrering er faktisk en revurdering`() {
        val behandlingService = BehandlingService(inMemoryRepositoryProvider, gatewayProvider)
        val sak = opprettInMemorySak(1 januar 2020)
        val migrering = behandlingService.finnEllerOpprettOrdinærBehandling(
            sak.id,
            VurderingsbehovOgÅrsak(
                listOf(VurderingsbehovMedPeriode(Vurderingsbehov.MIGRERING_FRA_ARENA)),
                ÅrsakTilOpprettelse.MIGRERING_FRA_ARENA
            )
        )

        assertThat(behandlingService.utledFaktiskBehandlingstype(migrering.id)).isEqualTo(TypeBehandling.Revurdering)
        assertThat(behandlingService.utledFaktiskBehandlingstyper(listOf(migrering)))
            .containsExactlyEntriesOf(mapOf(migrering.id to TypeBehandling.Revurdering))
    }

    @Test
    fun `meldekortbehandling etter avslag er revurdering`() {
        val behandlingService = BehandlingService(inMemoryRepositoryProvider, gatewayProvider)
        val meldekortbehandling = opprettRevurderingEtterAvslag(
            ÅrsakTilOpprettelse.MELDEKORT,
            Vurderingsbehov.MOTTATT_MELDEKORT
        )

        assertThat(behandlingService.utledFaktiskBehandlingstype(meldekortbehandling))
            .isEqualTo(TypeBehandling.Revurdering)
    }

    private fun opprettRevurderingEtterAvslag(
        årsak: ÅrsakTilOpprettelse,
        vararg vurderingsbehov: Vurderingsbehov
    ): Behandling {
        val behandlingRepository = inMemoryRepositoryProvider.provide<BehandlingRepository>()
        val (sak, førstegangsbehandling) = opprettInMemorySakOgBehandling(søknadsdato = 1 januar 2020)
        behandlingRepository.oppdaterBehandlingStatus(førstegangsbehandling.id, Status.AVSLUTTET)

        return behandlingRepository.opprettBehandling(
            sak.id,
            TypeBehandling.Revurdering,
            førstegangsbehandling.id,
            VurderingsbehovOgÅrsak(vurderingsbehov.map { VurderingsbehovMedPeriode(it) }, årsak)
        )
    }
}
