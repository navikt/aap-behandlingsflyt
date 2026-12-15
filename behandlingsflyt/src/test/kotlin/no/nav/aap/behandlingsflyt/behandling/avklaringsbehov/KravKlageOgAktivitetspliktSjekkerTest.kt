package no.nav.aap.behandlingsflyt.behandling.avklaringsbehov

import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.formkrav.FormkravRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.formkrav.FormkravVurdering
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.inMemoryRepositoryProvider
import no.nav.aap.komponenter.verdityper.Bruker
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDateTime

class KravKlageOgAktivitetspliktSjekkerTest {
    @Test
    fun `formkrav sammenlignes på faginnhold, ikke vurderingsproveniens`() {
        val behandlingId = BehandlingId(System.nanoTime())
        val repository = inMemoryRepositoryProvider.provide<FormkravRepository>()
        val sjekk = kravKlageOgAktivitetspliktSjekker(inMemoryRepositoryProvider)
            .getValue(Definisjon.VURDER_FORMKRAV)

        repository.lagre(behandlingId, formkravVurdering())
        val tidspunktFørProveniensendring = LocalDateTime.now().plusNanos(1)
        Thread.sleep(10)
        repository.lagre(
            behandlingId,
            formkravVurdering(
                vurdertAv = "annen-saksbehandler",
                opprettet = Instant.parse("2026-01-02T03:04:05Z"),
            )
        )

        assertFalse(sjekk.harEndring(behandlingId, tidspunktFørProveniensendring))

        val tidspunktFørFaginnholdsendring = LocalDateTime.now().plusNanos(1)
        Thread.sleep(10)
        repository.lagre(behandlingId, formkravVurdering(begrunnelse = "ny begrunnelse"))

        assertTrue(sjekk.harEndring(behandlingId, tidspunktFørFaginnholdsendring))
    }

    private fun formkravVurdering(
        begrunnelse: String = "begrunnelse",
        vurdertAv: String = "saksbehandler",
        opprettet: Instant = Instant.parse("2026-01-01T03:04:05Z"),
    ) = FormkravVurdering(
        begrunnelse = begrunnelse,
        erBrukerPart = true,
        erFristOverholdt = true,
        likevelBehandles = null,
        erKonkret = true,
        erSignert = true,
        vurdertAv = Bruker(vurdertAv),
        opprettet = opprettet,
    )
}
