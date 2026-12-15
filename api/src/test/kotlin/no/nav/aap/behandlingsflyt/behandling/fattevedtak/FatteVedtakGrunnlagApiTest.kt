package no.nav.aap.behandlingsflyt.behandling.fattevedtak

import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.VurderingEndretService
import no.nav.aap.behandlingsflyt.behandling.rettighetsperiode.VurderRettighetsperiodeRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.rettighetsperiode.RettighetsperiodeHarRett
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.rettighetsperiode.RettighetsperiodeVurdering
import no.nav.aap.behandlingsflyt.flyt.BehandlingFlyt
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryAvklaringsbehovRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.inMemoryRepositoryProvider
import no.nav.aap.komponenter.verdityper.Bruker
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDateTime

class FatteVedtakGrunnlagApiTest {
    @Test
    fun `endringer vises også for behov som ikke selv ble returnert`() {
        val id = BehandlingId(74001)
        val definisjon = Definisjon.VURDER_RETTIGHETSPERIODE
        val saksbehandler = Bruker("S123456")
        val behov = InMemoryAvklaringsbehovRepository.hentAvklaringsbehovene(id)
        val repository = inMemoryRepositoryProvider.provide<VurderRettighetsperiodeRepository>()
        val vurdering = RettighetsperiodeVurdering(
            null, "Ingen tidligere rett", RettighetsperiodeHarRett.Nei, saksbehandler, LocalDateTime.now()
        )
        repository.lagreVurdering(id, vurdering)
        InMemoryAvklaringsbehovRepository.opprett(id, definisjon, definisjon.løsesISteg)
        behov.løsAvklaringsbehov(definisjon, "", saksbehandler)

        fun respons() = beslutterVurdering(
            behov, BehandlingFlyt(emptyList()), id, VurderingEndretService(inMemoryRepositoryProvider)
        ).single { it.definisjon == definisjon.kode }

        assertThat(respons().endretSidenSist).isNull()
        val fatteVedtak = Definisjon.FATTE_VEDTAK
        InMemoryAvklaringsbehovRepository.opprett(id, fatteVedtak, fatteVedtak.løsesISteg)
        behov.løsAvklaringsbehov(fatteVedtak, "Returnerer en annen vurdering", Bruker("B123456"))
        assertThat(respons().endretSidenSist).isFalse()

        repository.lagreVurdering(id, vurdering.copy(begrunnelse = "Kravdatoen er vurdert på nytt"))
        val endret = respons()
        assertThat(endret.endretSidenSist).isTrue()
        assertThat(endret.godkjent).isNull()
    }

    @Test
    fun `nytt behov merkes som endret selv om grunnlaget allerede var kopiert inn`() {
        val id = BehandlingId(74002)
        val definisjon = Definisjon.VURDER_RETTIGHETSPERIODE
        val saksbehandler = Bruker("S123456")
        val behov = InMemoryAvklaringsbehovRepository.hentAvklaringsbehovene(id)
        val repository = inMemoryRepositoryProvider.provide<VurderRettighetsperiodeRepository>()
        repository.lagreVurdering(id, RettighetsperiodeVurdering(
            null, "Ingen tidligere rett", RettighetsperiodeHarRett.Nei, saksbehandler, LocalDateTime.now()
        ))
        val fatteVedtak = Definisjon.FATTE_VEDTAK
        InMemoryAvklaringsbehovRepository.opprett(id, fatteVedtak, fatteVedtak.løsesISteg)
        behov.løsAvklaringsbehov(fatteVedtak, "", Bruker("B123456"))
        InMemoryAvklaringsbehovRepository.opprett(id, definisjon, definisjon.løsesISteg)
        behov.løsAvklaringsbehov(definisjon, "", saksbehandler)

        val vurderinger = beslutterVurdering(
            behov, BehandlingFlyt(emptyList()), id, VurderingEndretService(inMemoryRepositoryProvider)
        )
        assertThat(vurderinger.single { it.definisjon == definisjon.kode }.endretSidenSist).isTrue()
    }
}
