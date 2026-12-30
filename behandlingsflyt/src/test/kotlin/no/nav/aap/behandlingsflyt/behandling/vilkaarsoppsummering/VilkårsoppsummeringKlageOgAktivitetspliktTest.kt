package no.nav.aap.behandlingsflyt.behandling.vilkaarsoppsummering

import no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt.Aktivitetsplikt11_7Vurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt.Aktivitetsplikt11_9Vurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt.Brudd
import no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt.Grunn
import no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt.Utfall
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.Hjemmel
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.formkrav.FormkravVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.klagebehandling.KlageInnstilling
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.klagebehandling.kontor.KlagevurderingKontor
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.klagebehandling.nay.KlagevurderingNay
import no.nav.aap.behandlingsflyt.help.opprettInMemorySak
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.kontrakt.behandling.TypeBehandling
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.Behandling
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.VurderingsbehovOgÅrsak
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.ÅrsakTilOpprettelse
import no.nav.aap.behandlingsflyt.test.februar
import no.nav.aap.behandlingsflyt.integrasjon.createGatewayProvider
import no.nav.aap.behandlingsflyt.test.AlleAvskruddUnleash
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.ImMemoryKlagebehandlingNayRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryAktivitetsplikt11_7Repository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryAktivitetsplikt11_9Repository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryAvklaringsbehovRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryBehandlingRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryFormkravRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryKlagebehandlingKontorRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemorySakRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.inMemoryRepositoryProvider
import no.nav.aap.behandlingsflyt.test.januar
import no.nav.aap.behandlingsflyt.test.mars
import no.nav.aap.komponenter.verdityper.Bruker
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.Instant

class VilkårsoppsummeringKlageOgAktivitetspliktTest {
    private val service = VilkårsoppsummeringService(
        inMemoryRepositoryProvider, createGatewayProvider { register<AlleAvskruddUnleash>() }
    )
    private val saksbehandler = Bruker("Z123456")
    private val tidspunkt = Instant.parse("2026-01-02T10:00:00Z")

    @Test
    fun `formkrav gir innhold med alle svarene og status etter om kravene er oppfylt`() {
        val behandling = nyBehandling(TypeBehandling.Klage)
        opprettOgLøs(behandling, Definisjon.VURDER_FORMKRAV)
        InMemoryFormkravRepository.lagre(
            behandling.id,
            FormkravVurdering(
                begrunnelse = "Formkrav",
                erBrukerPart = true,
                erFristOverholdt = false,
                likevelBehandles = true,
                erKonkret = true,
                erSignert = false,
                vurdertAv = saksbehandler,
                opprettet = tidspunkt
            )
        )

        val oppsummering = service.utled(behandling).single()
        assertThat(oppsummering.avklaringsbehovKode).isEqualTo(Definisjon.VURDER_FORMKRAV.kode)
        val vurdering = oppsummering.vurderinger.single()
        assertThat(vurdering.status).isEqualTo(VurderingStatus.IKKE_OPPFYLT)
        assertThat(vurdering.innhold).isEqualTo(
            FormkravInnhold(
                begrunnelse = "Formkrav",
                erBrukerPart = true,
                erFristOverholdt = false,
                likevelBehandles = true,
                erKonkret = true,
                erSignert = false
            )
        )
    }

    @Test
    fun `klagevurdering fra kontor og nay gir hver sin innholdstype i flytrekkefølge`() {
        val behandling = nyBehandling(TypeBehandling.Klage)
        opprettOgLøs(behandling, Definisjon.VURDER_KLAGE_NAY)
        opprettOgLøs(behandling, Definisjon.VURDER_KLAGE_KONTOR)
        InMemoryKlagebehandlingKontorRepository.lagre(
            behandling.id,
            KlagevurderingKontor(
                begrunnelse = "Kontor",
                notat = "Internt notat",
                innstilling = KlageInnstilling.OPPRETTHOLD,
                vilkårSomOpprettholdes = listOf(Hjemmel.FOLKETRYGDLOVEN_11_5),
                vilkårSomOmgjøres = emptyList(),
                vurdertAv = saksbehandler,
                opprettet = tidspunkt
            )
        )
        ImMemoryKlagebehandlingNayRepository.lagre(
            behandling.id,
            KlagevurderingNay(
                begrunnelse = "Nay",
                notat = null,
                innstilling = KlageInnstilling.DELVIS_OMGJØR,
                vilkårSomOpprettholdes = listOf(Hjemmel.FOLKETRYGDLOVEN_11_6),
                vilkårSomOmgjøres = listOf(Hjemmel.FOLKETRYGDLOVEN_11_5),
                vurdertAv = saksbehandler,
                opprettet = tidspunkt
            )
        )

        val oppsummering = service.utled(behandling)
        assertThat(oppsummering.map { it.avklaringsbehovKode })
            .containsExactly(Definisjon.VURDER_KLAGE_KONTOR.kode, Definisjon.VURDER_KLAGE_NAY.kode)
        val kontor = oppsummering[0].vurderinger.single()
        val nay = oppsummering[1].vurderinger.single()
        assertThat(kontor.status).isNull()
        assertThat(kontor.innhold).isEqualTo(
            KlagevurderingKontorInnhold(
                "Kontor", "Internt notat", KlageInnstilling.OPPRETTHOLD,
                listOf(Hjemmel.FOLKETRYGDLOVEN_11_5), emptyList()
            )
        )
        assertThat(nay.status).isNull()
        assertThat(nay.innhold).isEqualTo(
            KlagevurderingNayInnhold(
                "Nay", null, KlageInnstilling.DELVIS_OMGJØR,
                listOf(Hjemmel.FOLKETRYGDLOVEN_11_6), listOf(Hjemmel.FOLKETRYGDLOVEN_11_5)
            )
        )
    }

    @Test
    fun `brudd på 11-7 gjelder fra dato til neste vurdering og har forrige behandlings vurdering som historikk`() {
        val forrige = nyBehandling(TypeBehandling.Aktivitetsplikt)
        val gammel = brudd11_7(forrige, fom = 1 januar 2026, erOppfylt = true)
        InMemoryAktivitetsplikt11_7Repository.lagre(forrige.id, listOf(gammel))
        val behandling = nyBehandling(TypeBehandling.Aktivitetsplikt, forrige)
        opprettOgLøs(behandling, Definisjon.VURDER_BRUDD_11_7)
        val ny = brudd11_7(behandling, fom = 1 mars 2026, erOppfylt = false, utfall = Utfall.STANS)
        InMemoryAktivitetsplikt11_7Repository.lagre(behandling.id, listOf(gammel, ny))

        val vurderinger = service.utled(behandling).single().vurderinger

        assertThat(vurderinger.map { it.fom to it.tom })
            .containsExactly((1 januar 2026) to (28 februar 2026), (1 mars 2026) to null)
        assertThat(vurderinger.map { it.status })
            .containsExactly(VurderingStatus.OPPFYLT, VurderingStatus.IKKE_OPPFYLT)
        assertThat(vurderinger.map { it.vurdertIDenneBehandlingen }).containsExactly(false, true)
        assertThat(vurderinger[1].innhold)
            .isEqualTo(Aktivitetsplikt11_7Innhold("Brudd 11-7", false, Utfall.STANS, false))
        assertThat(vurderinger[1].tidligereVurderinger.map { it.innhold })
            .containsExactly(Aktivitetsplikt11_7Innhold("Brudd 11-7", true, null, false))
    }

    @Test
    fun `hvert brudd på 11-9 er en egen vurdering for én dato`() {
        val behandling = nyBehandling(TypeBehandling.Aktivitetsplikt11_9)
        opprettOgLøs(behandling, Definisjon.VURDER_BRUDD_11_9)
        InMemoryAktivitetsplikt11_9Repository.lagre(
            behandling.id,
            setOf(
                brudd11_9(behandling, 10 februar 2026, Grunn.RIMELIG_GRUNN, Brudd.IKKE_MØTT_TIL_MØTE),
                brudd11_9(behandling, 3 februar 2026, Grunn.IKKE_RIMELIG_GRUNN, Brudd.IKKE_SENDT_DOKUMENTASJON)
            )
        )

        val vurderinger = service.utled(behandling).single().vurderinger

        assertThat(vurderinger.map { it.fom to it.tom })
            .containsExactly((3 februar 2026) to (3 februar 2026), (10 februar 2026) to (10 februar 2026))
        assertThat(vurderinger.map { it.status }).containsOnlyNulls()
        assertThat(vurderinger.map { it.innhold }).containsExactly(
            Aktivitetsplikt11_9Innhold(
                "Brudd 11-9", 3 februar 2026, Grunn.IKKE_RIMELIG_GRUNN, Brudd.IKKE_SENDT_DOKUMENTASJON
            ),
            Aktivitetsplikt11_9Innhold("Brudd 11-9", 10 februar 2026, Grunn.RIMELIG_GRUNN, Brudd.IKKE_MØTT_TIL_MØTE)
        )
    }

    @Test
    fun `ny vurdering av samme dato for 11-9 er gjeldende og det iverksatte bruddet er historikk`() {
        val forrige = nyBehandling(TypeBehandling.Aktivitetsplikt11_9)
        val iverksatt = brudd11_9(forrige, 3 februar 2026, Grunn.IKKE_RIMELIG_GRUNN, Brudd.IKKE_MØTT_TIL_MØTE)
        InMemoryAktivitetsplikt11_9Repository.lagre(forrige.id, setOf(iverksatt))
        val behandling = nyBehandling(TypeBehandling.Aktivitetsplikt11_9, forrige)
        opprettOgLøs(behandling, Definisjon.VURDER_BRUDD_11_9)
        val ny = brudd11_9(behandling, 3 februar 2026, Grunn.RIMELIG_GRUNN, Brudd.IKKE_MØTT_TIL_MØTE)
            .copy(begrunnelse = "Ny vurdering", opprettet = tidspunkt.plusSeconds(60))
        InMemoryAktivitetsplikt11_9Repository.lagre(behandling.id, setOf(ny, iverksatt))

        val vurdering = service.utled(behandling).single().vurderinger.single()

        assertThat(vurdering.vurdertIDenneBehandlingen).isTrue()
        assertThat(vurdering.innhold).isEqualTo(
            Aktivitetsplikt11_9Innhold(
                "Ny vurdering", 3 februar 2026, Grunn.RIMELIG_GRUNN, Brudd.IKKE_MØTT_TIL_MØTE
            )
        )
        assertThat(vurdering.tidligereVurderinger.map { it.innhold }).containsExactly(
            Aktivitetsplikt11_9Innhold(
                "Brudd 11-9", 3 februar 2026, Grunn.IKKE_RIMELIG_GRUNN, Brudd.IKKE_MØTT_TIL_MØTE
            )
        )
    }

    @Test
    @Suppress("DEPRECATION")
    fun `utfaset effektuering av 11-7 gir ikke avklaringsbehov i oppsummeringen`() {
        val behandling = nyBehandling(TypeBehandling.Aktivitetsplikt)
        opprettOgLøs(behandling, Definisjon.EFFEKTUER_11_7)

        assertThat(service.utled(behandling)).isEmpty()
    }

    private fun nyBehandling(type: TypeBehandling, forrige: Behandling? = null): Behandling =
        InMemoryBehandlingRepository.opprettBehandling(
            sakId = forrige?.let { InMemorySakRepository.hent(it.sakId).id }
                ?: opprettInMemorySak(1 januar 2026).id,
            typeBehandling = type,
            vurderingsbehovOgÅrsak = VurderingsbehovOgÅrsak(emptyList(), ÅrsakTilOpprettelse.SØKNAD),
            forrigeBehandlingId = forrige?.id
        )

    private fun opprettOgLøs(behandling: Behandling, definisjon: Definisjon) {
        val behovene = InMemoryAvklaringsbehovRepository.hentAvklaringsbehovene(behandling.id)
        behovene.opprett(definisjon, definisjon.løsesISteg, null, null, null, gradBehov = null)
        behovene.løsAvklaringsbehov(definisjon, "", saksbehandler)
    }

    private fun brudd11_7(
        behandling: Behandling,
        fom: java.time.LocalDate,
        erOppfylt: Boolean,
        utfall: Utfall? = null
    ) = Aktivitetsplikt11_7Vurdering(
        begrunnelse = "Brudd 11-7",
        erOppfylt = erOppfylt,
        utfall = utfall,
        vurdertAv = saksbehandler,
        fom = fom,
        opprettet = tidspunkt,
        vurdertIBehandling = behandling.id,
        skalIgnorereVarselFrist = false
    )

    private fun brudd11_9(behandling: Behandling, dato: java.time.LocalDate, grunn: Grunn, brudd: Brudd) =
        Aktivitetsplikt11_9Vurdering(
            dato = dato,
            begrunnelse = "Brudd 11-9",
            grunn = grunn,
            brudd = brudd,
            vurdertAv = saksbehandler,
            opprettet = tidspunkt,
            vurdertIBehandling = behandling.id
        )
}
