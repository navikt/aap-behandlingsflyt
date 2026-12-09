package no.nav.aap.krav

import no.nav.aap.behandlingsflyt.SYSTEMBRUKER
import no.nav.aap.behandlingsflyt.behandling.avslag11_27.Avslag11_27Grunnlag
import no.nav.aap.behandlingsflyt.behandling.avslag11_27.Avslag11_27Vurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Kravreferanse
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.OverstyrMuligRettFra
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.OverstyrMuligRettFraÅrsak
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.RelevantSøknadKrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Søknadsdato
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.SøknadsdatoÅrsak
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Tilleggsopplysning
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.komponenter.verdityper.Bruker
import no.nav.aap.verdityper.dokument.JournalpostId
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate

class DelautomatiskKravvurderingTest {
    private val behandlingId = BehandlingId(1L)
    private val forrigeBehandlingId = BehandlingId(2L)
    private val saksbehandler = Bruker("Z123456")
    private val datoA = LocalDate.of(2026, 1, 1)
    private val datoB = LocalDate.of(2026, 2, 1)
    private val datoC = LocalDate.of(2026, 3, 1)
    private val datoD = LocalDate.of(2026, 4, 1)
    private val tidspunkt = Instant.parse("2026-05-01T10:00:00Z")

    @Test
    fun `uten krav blir tidligste søknad nytt krav og øvrige tilleggsopplysninger`() {
        val søknadA = søknad("S-A", datoB)
        val søknadB = søknad("S-B", datoA)
        val resultat = vurder(listOf(søknadA, søknadB))

        assertThat(resultat.uklareSøknader).isEmpty()
        assertThat(resultat.systemvurderinger).hasSize(2)
        val nyttKrav = vurdering(resultat, søknadB.journalpostId) as RelevantSøknadKrav
        assertThat(nyttKrav.søknadsdato.dato).isEqualTo(datoA)
        assertThat(nyttKrav.muligRettFra).isEqualTo(datoA)
        assertThat(nyttKrav.vurdertAv).isEqualTo(SYSTEMBRUKER)
        assertThat(vurdering(resultat, søknadA.journalpostId)).isInstanceOf(Tilleggsopplysning::class.java)
    }

    @Test
    fun `søknad før ikke avslått krav tar over mens søknad på eller etter blir tilleggsopplysning`() {
        val ikkeAvslåttKrav = krav(datoB)
        val før = søknad("S-FØR", datoA)
        val sammeDato = søknad("S-SAMME", datoB)
        val etter = søknad("S-ETTER", datoC)

        val resultat = vurder(listOf(etter, sammeDato, før), krav = setOf(ikkeAvslåttKrav))

        assertThat(resultat.uklareSøknader).isEmpty()
        val nyttKrav = vurdering(resultat, før.journalpostId) as RelevantSøknadKrav
        assertThat(nyttKrav.søknadsdato.dato).isEqualTo(datoA)
        assertThat(nyttKrav.muligRettFra).isEqualTo(datoA)
        val nedgradertKrav = vurdering(resultat, ikkeAvslåttKrav.journalpostId) as Tilleggsopplysning
        assertThat(nedgradertKrav.referanse).isEqualTo(ikkeAvslåttKrav.referanse)
        assertThat(nedgradertKrav.journalpostId).isEqualTo(ikkeAvslåttKrav.journalpostId)
        assertThat(vurdering(resultat, sammeDato.journalpostId)).isInstanceOf(Tilleggsopplysning::class.java)
        assertThat(vurdering(resultat, etter.journalpostId)).isInstanceOf(Tilleggsopplysning::class.java)
    }

    @Test
    fun `overstyring følger med bare når den er før søknaden som tar over`() {
        val overstyring = OverstyrMuligRettFra(
            dato = datoA.plusDays(10),
            årsak = OverstyrMuligRettFraÅrsak.IkkeIStandTilÅSøkeTidligere,
            begrunnelse = "Overstyrt",
        )
        val ikkeAvslåttKrav = krav(datoC, overstyrMuligRettFra = overstyring)
        val søknadEtterOverstyring = søknad("S-ETTER-OVERSTYRING", datoB)
        val søknadFørOverstyring = søknad("S-FØR-OVERSTYRING", datoA)

        val resultatEtter = vurder(listOf(søknadEtterOverstyring), krav = setOf(ikkeAvslåttKrav))
        val resultatFør = vurder(listOf(søknadFørOverstyring), krav = setOf(ikkeAvslåttKrav))

        val kravEtter = vurdering(resultatEtter, søknadEtterOverstyring.journalpostId) as RelevantSøknadKrav
        assertThat(kravEtter.overstyrMuligRettFra).isEqualTo(overstyring)
        assertThat(kravEtter.muligRettFra).isEqualTo(overstyring.dato)
        val kravFør = vurdering(resultatFør, søknadFørOverstyring.journalpostId) as RelevantSøknadKrav
        assertThat(kravFør.overstyrMuligRettFra).isNull()
        assertThat(kravFør.muligRettFra).isEqualTo(datoA)
    }

    @Test
    fun `søknad før krav saksbehandler har vurdert blir uklar og kravet beholdes`() {
        val kravVurdertIBehandling = krav(datoB, vurdertAv = saksbehandler, vurdertIBehandling = behandlingId)
        val før = søknad("S-FØR", datoA)
        val etter = søknad("S-ETTER", datoC)

        val resultat = vurder(listOf(før, etter), krav = setOf(kravVurdertIBehandling))

        assertThat(resultat.systemvurderinger).hasSize(1)
        assertThat(vurdering(resultat, etter.journalpostId)).isInstanceOf(Tilleggsopplysning::class.java)
        assertThat(resultat.uklareSøknader.map { it.journalpostId }).containsExactly(før.journalpostId)
        assertThat(resultat.systemvurderinger).doesNotContain(kravVurdertIBehandling)
    }

    @Test
    fun `søknader etter avslått krav blir nytt krav og tilleggsopplysninger`() {
        val avslåttKrav = krav(datoA)
        val søknadA = søknad("S-A", datoC)
        val søknadB = søknad("S-B", datoD)

        val resultat = vurder(
            listOf(søknadB, søknadA),
            krav = setOf(avslåttKrav),
            avslag = setOf(avslag(avslåttKrav)),
        )

        assertThat(resultat.uklareSøknader).isEmpty()
        assertThat(vurdering(resultat, søknadA.journalpostId)).isInstanceOf(RelevantSøknadKrav::class.java)
        assertThat(vurdering(resultat, søknadB.journalpostId)).isInstanceOf(Tilleggsopplysning::class.java)
    }

    @Test
    fun `søknad på eller før avslått krav gjør alle søknader uklare`() {
        val avslåttKrav = krav(datoB)
        val etter = søknad("S-ETTER", datoC)
        val påSammeDato = søknad("S-SAMME", datoB)
        val før = søknad("S-FØR", datoA)

        val resultat = vurder(
            listOf(etter, påSammeDato),
            krav = setOf(avslåttKrav),
            avslag = setOf(avslag(avslåttKrav)),
        )
        val resultatFør = vurder(
            listOf(etter, før),
            krav = setOf(avslåttKrav),
            avslag = setOf(avslag(avslåttKrav)),
        )

        assertThat(resultat.systemvurderinger).isEmpty()
        assertThat(resultat.uklareSøknader.map { it.journalpostId })
            .containsExactlyInAnyOrder(etter.journalpostId, påSammeDato.journalpostId)
        assertThat(resultatFør.systemvurderinger).isEmpty()
        assertThat(resultatFør.uklareSøknader.map { it.journalpostId })
            .containsExactlyInAnyOrder(etter.journalpostId, før.journalpostId)
    }

    @Test
    fun `søknad før avslått krav gjør også senere søknad uklar uten systemforslag`() {
        val avslåttKrav = krav(datoB)
        val før = søknad("S1", datoA)
        val etter = søknad("S2", datoC)

        val resultat = vurder(
            listOf(før, etter),
            krav = setOf(avslåttKrav),
            avslag = setOf(avslag(avslåttKrav)),
        )

        assertThat(resultat.systemvurderinger).isEmpty()
        assertThat(resultat.uklareSøknader.map { it.journalpostId }).containsExactlyInAnyOrder(
            før.journalpostId,
            etter.journalpostId,
        )
    }

    @Test
    fun `med avslått krav blir søknad etter ikke avslått krav tilleggsopplysning mens søknad på eller før blir uklar`() {
        val avslåttKrav = krav(datoA)
        val ikkeAvslåttKrav = krav(datoB)
        val etter = søknad("S-ETTER", datoD)
        val sammeDato = søknad("S-SAMME", datoB)
        val før = søknad("S-FØR", datoA)

        val resultat = vurder(
            listOf(etter, sammeDato, før),
            krav = setOf(avslåttKrav, ikkeAvslåttKrav),
            avslag = setOf(avslag(avslåttKrav)),
        )

        assertThat(resultat.systemvurderinger).hasSize(1)
        assertThat(vurdering(resultat, etter.journalpostId)).isInstanceOf(Tilleggsopplysning::class.java)
        assertThat(resultat.uklareSøknader.map { it.journalpostId })
            .containsExactlyInAnyOrder(sammeDato.journalpostId, før.journalpostId)
    }

    @Test
    fun `flere ikke avslåtte krav gir uklare søknader når saksbehandler har opprettet et krav i behandlingen`() {
        val kravA = krav(datoA, vurdertIBehandling = forrigeBehandlingId)
        val kravB = krav(datoB, vurdertAv = saksbehandler, vurdertIBehandling = behandlingId)
        val søknader = listOf(søknad("S-A", datoC), søknad("S-B", datoD))

        val resultat = vurder(søknader, krav = setOf(kravA, kravB))

        assertThat(resultat.systemvurderinger).isEmpty()
        assertThat(resultat.uklareSøknader.map { it.journalpostId })
            .containsExactlyInAnyOrderElementsOf(søknader.map { it.journalpostId })
    }

    @Test
    fun `søknader med manuell eller vedtatt vurdering utelates uten å bli uklare`() {
        val manueltVurdert = søknad("S-MANUELL", datoA)
        val alleredeVedtatt = søknad("S-VEDTATT", datoB)
        val manuellVurdering = Tilleggsopplysning(
            referanse = Kravreferanse.ny(),
            journalpostId = manueltVurdert.journalpostId,
            vurdertAv = saksbehandler,
            begrunnelse = "Vurdert av saksbehandler",
            vurdertIBehandling = behandlingId,
            opprettet = tidspunkt,
        )
        val vedtattVurdering = krav(
            dato = alleredeVedtatt.mottattDato,
            journalpostId = alleredeVedtatt.journalpostId,
            vurdertIBehandling = forrigeBehandlingId,
        )

        val resultat = vurder(
            listOf(manueltVurdert, alleredeVedtatt),
            vedtatte = setOf(vedtattVurdering),
            vurderingerIBehandling = setOf(manuellVurdering),
        )

        assertThat(resultat.systemvurderinger).isEmpty()
        assertThat(resultat.uklareSøknader).isEmpty()
    }

    @Test
    fun `ny kjøring gjenbruker systemvurderingene uendret`() {
        val søknader = listOf(søknad("S-A", datoA), søknad("S-B", datoB))
        val førsteResultat = vurder(søknader)
        val senereTidspunkt = tidspunkt.plusSeconds(60)

        val andreResultat = vurder(
            søknader,
            vurderingerIBehandling = førsteResultat.systemvurderinger,
            tidspunkt = senereTidspunkt,
        )

        assertThat(andreResultat.systemvurderinger).isEqualTo(førsteResultat.systemvurderinger)
        assertThat(andreResultat.systemvurderinger.map { it.opprettet }).containsOnly(tidspunkt)
    }

    @Test
    fun `systemforslag for tydelig søknad endres ikke når saksbehandler vurderer uklar søknad`() {
        val avslåttKrav = krav(datoA)
        val ikkeAvslåttKrav = krav(datoB)
        val uklarSøknad = søknad("S-UKLAR", datoA.plusDays(15))
        val tydeligSøknad = søknad("S-TYDELIG", datoC)
        val søknader = listOf(uklarSøknad, tydeligSøknad)
        val førsteResultat = vurder(
            søknader,
            krav = setOf(avslåttKrav, ikkeAvslåttKrav),
            avslag = setOf(avslag(avslåttKrav)),
        )
        val førsteSystemforslag = vurdering(førsteResultat, tydeligSøknad.journalpostId)
        val manuellVurdering = Tilleggsopplysning(
            referanse = Kravreferanse.ny(),
            journalpostId = uklarSøknad.journalpostId,
            vurdertAv = saksbehandler,
            begrunnelse = "Vurdert av saksbehandler",
            vurdertIBehandling = behandlingId,
            opprettet = tidspunkt,
        )

        val andreResultat = vurder(
            søknader,
            krav = setOf(avslåttKrav, ikkeAvslåttKrav),
            vurderingerIBehandling = førsteResultat.systemvurderinger + manuellVurdering,
            avslag = setOf(avslag(avslåttKrav)),
            tidspunkt = tidspunkt.plusSeconds(60),
        )

        assertThat(førsteResultat.uklareSøknader.map { it.journalpostId }).containsExactly(uklarSøknad.journalpostId)
        assertThat(andreResultat.uklareSøknader).isEmpty()
        assertThat(vurdering(andreResultat, tydeligSøknad.journalpostId)).isEqualTo(førsteSystemforslag)
    }

    @Test
    fun `ny systemvurdering gjenbruker referanse fra tidligere systemvurdering av samme journalpost`() {
        val søknad = søknad("S-A", datoA)
        val tidligereVurdering = Tilleggsopplysning(
            referanse = Kravreferanse.ny(),
            journalpostId = søknad.journalpostId,
            vurdertAv = SYSTEMBRUKER,
            begrunnelse = DelautomatiskKravvurdering.BEGRUNNELSE,
            vurdertIBehandling = behandlingId,
            opprettet = tidspunkt,
        )

        val resultat = vurder(listOf(søknad), vurderingerIBehandling = setOf(tidligereVurdering))

        val nyttKrav = vurdering(resultat, søknad.journalpostId) as RelevantSøknadKrav
        assertThat(nyttKrav.referanse).isEqualTo(tidligereVurdering.referanse)
        assertThat(nyttKrav).isNotEqualTo(tidligereVurdering)
    }

    @Test
    fun `uten manuell vurdering tar tilbakedatert søknad over tidligere systemkrav`() {
        val søknadA = søknad("S-A", datoB)
        val førsteResultat = vurder(listOf(søknadA))
        val tidligereSystemkrav = vurdering(førsteResultat, søknadA.journalpostId)
        val søknadFørA = søknad("S0", datoA)

        val resultat = vurder(
            listOf(søknadA, søknadFørA),
            vurderingerIBehandling = førsteResultat.systemvurderinger,
        )

        assertThat(resultat.uklareSøknader).isEmpty()
        val nyttKrav = vurdering(resultat, søknadFørA.journalpostId) as RelevantSøknadKrav
        assertThat(nyttKrav.søknadsdato.dato).isEqualTo(datoA)
        assertThat(vurdering(resultat, søknadA.journalpostId)).isInstanceOf(Tilleggsopplysning::class.java)
        assertThat(vurdering(resultat, søknadA.journalpostId).referanse).isEqualTo(tidligereSystemkrav.referanse)
    }

    @Test
    fun `manuell vurdering holder tidligere systemforslag fast`() {
        val søknadA = søknad("S-A", datoA)
        val søknadB = søknad("S-B", datoB)
        val førsteResultat = vurder(listOf(søknadA))
        val tidligereSystemkrav = vurdering(førsteResultat, søknadA.journalpostId)
        val manueltKravB = krav(
            dato = datoB,
            journalpostId = søknadB.journalpostId,
            vurdertIBehandling = behandlingId,
        )

        val resultat = vurder(
            listOf(søknadA, søknadB),
            vurderingerIBehandling = førsteResultat.systemvurderinger + manueltKravB,
        )

        assertThat(resultat.uklareSøknader).isEmpty()
        assertThat(resultat.systemvurderinger.single { it.journalpostId == søknadA.journalpostId })
            .isSameAs(tidligereSystemkrav)
    }

    @Test
    fun `manuell vurdering lar senere ny søknad vurderes mot alt vurdert`() {
        val søknadA = søknad("S-A", datoA)
        val søknadB = søknad("S-B", datoB)
        val søknadS3 = søknad("S3", datoC)
        val førsteResultat = vurder(listOf(søknadA))
        val tidligereSystemkrav = vurdering(førsteResultat, søknadA.journalpostId)
        val manueltTilleggB = Tilleggsopplysning(
            referanse = Kravreferanse.ny(),
            journalpostId = søknadB.journalpostId,
            vurdertAv = saksbehandler,
            begrunnelse = "Vurdert av saksbehandler",
            vurdertIBehandling = behandlingId,
            opprettet = tidspunkt,
        )

        val resultat = vurder(
            listOf(søknadA, søknadB, søknadS3),
            vurderingerIBehandling = førsteResultat.systemvurderinger + manueltTilleggB,
        )

        assertThat(resultat.uklareSøknader).isEmpty()
        assertThat(vurdering(resultat, søknadS3.journalpostId)).isInstanceOf(Tilleggsopplysning::class.java)
        assertThat(resultat.systemvurderinger.single { it.journalpostId == søknadA.journalpostId })
            .isSameAs(tidligereSystemkrav)
    }

    @Test
    fun `manuell vurdering gjør alle nye søknader uklare når en ikke er senere enn vurderte søknader`() {
        val søknadA = søknad("S-A", datoA)
        val søknadB = søknad("S-B", datoB)
        val søknadPåDatoB = søknad("S-NY-PÅ", datoB)
        val søknadEtterB = søknad("S-NY-ETTER", datoC)
        val førsteResultat = vurder(listOf(søknadA))
        val tidligereSystemkrav = vurdering(førsteResultat, søknadA.journalpostId)
        val manueltTilleggB = Tilleggsopplysning(
            referanse = Kravreferanse.ny(),
            journalpostId = søknadB.journalpostId,
            vurdertAv = saksbehandler,
            begrunnelse = "Vurdert av saksbehandler",
            vurdertIBehandling = behandlingId,
            opprettet = tidspunkt,
        )

        val resultat = vurder(
            listOf(søknadA, søknadB, søknadPåDatoB, søknadEtterB),
            vurderingerIBehandling = førsteResultat.systemvurderinger + manueltTilleggB,
        )

        assertThat(resultat.uklareSøknader.map { it.journalpostId })
            .containsExactlyInAnyOrder(søknadPåDatoB.journalpostId, søknadEtterB.journalpostId)
        assertThat(resultat.uklareSøknader).allSatisfy {
            assertThat(it.årsak).contains("allerede er vurdert")
        }
        assertThat(resultat.systemvurderinger.single { it.journalpostId == søknadA.journalpostId })
            .isSameAs(tidligereSystemkrav)
    }

    @Test
    fun `ny søknad før manuelt vurdert vedtatt krav blir uklar mens senere søknad blir tilleggsopplysning`() {
        val vedtattKrav = krav(datoB)
        val overstyring = OverstyrMuligRettFra(
            dato = datoA.plusDays(10),
            årsak = OverstyrMuligRettFraÅrsak.IkkeIStandTilÅSøkeTidligere,
            begrunnelse = "Overstyrt",
        )
        val manueltVurdertKrav = vedtattKrav.copy(
            vurdertIBehandling = behandlingId,
            opprettet = tidspunkt.plusSeconds(60),
            overstyrMuligRettFra = overstyring,
        )
        val søknadFørKrav = søknad("S-FØR-K", datoA)
        val søknadEtterKrav = søknad("S-ETTER-K", datoC)

        val resultat = vurder(
            listOf(søknadFørKrav, søknadEtterKrav),
            vedtatte = setOf(vedtattKrav),
            vurderingerIBehandling = setOf(manueltVurdertKrav),
        )

        assertThat(resultat.uklareSøknader.map { it.journalpostId }).containsExactly(søknadFørKrav.journalpostId)
        assertThat(resultat.uklareSøknader.single().årsak).contains("søknad før krav saksbehandler har vurdert")
        assertThat(vurdering(resultat, søknadEtterKrav.journalpostId)).isInstanceOf(Tilleggsopplysning::class.java)
    }

    @Test
    fun `manuell vurdering holder systemforslag fast når avslagsgrunnlaget endres`() {
        val kravA = krav(datoA)
        val søknadS = søknad("S", datoB)
        val søknadManuell = søknad("S-MANUELL", datoC)
        val førsteResultat = vurder(listOf(søknadS), vedtatte = setOf(kravA))
        val tidligereSystemtillegg = vurdering(førsteResultat, søknadS.journalpostId)
        val manuellVurdering = Tilleggsopplysning(
            referanse = Kravreferanse.ny(),
            journalpostId = søknadManuell.journalpostId,
            vurdertAv = saksbehandler,
            begrunnelse = "Vurdert av saksbehandler",
            vurdertIBehandling = behandlingId,
            opprettet = tidspunkt,
        )

        val resultat = vurder(
            listOf(søknadS, søknadManuell),
            vedtatte = setOf(kravA),
            vurderingerIBehandling = førsteResultat.systemvurderinger + manuellVurdering,
            avslag = setOf(avslag(kravA)),
        )

        assertThat(resultat.uklareSøknader).isEmpty()
        assertThat(resultat.systemvurderinger.single { it.journalpostId == søknadS.journalpostId })
            .isSameAs(tidligereSystemtillegg)
        assertThat(vurdering(resultat, søknadS.journalpostId)).isInstanceOf(Tilleggsopplysning::class.java)
    }

    private fun vurder(
        søknader: List<DelautomatiskKravvurdering.Søknad>,
        krav: Set<KravVurdering> = emptySet(),
        vedtatte: Set<KravVurdering> = emptySet(),
        vurderingerIBehandling: Set<KravVurdering> = emptySet(),
        avslag: Set<Avslag11_27Vurdering> = emptySet(),
        tidspunkt: Instant = this.tidspunkt,
    ): DelautomatiskKravvurdering.Resultat = DelautomatiskKravvurdering(
        behandlingId = behandlingId,
        vedtatteVurderinger = vedtatte + krav.filter { it.vurdertIBehandling != behandlingId },
        vurderingerIBehandling = vurderingerIBehandling + krav.filter { it.vurdertIBehandling == behandlingId },
        avslag11_27Grunnlag = avslag.takeIf { it.isNotEmpty() }?.let(::Avslag11_27Grunnlag),
        tidspunkt = tidspunkt,
    ).vurder(søknader)

    private fun vurdering(
        resultat: DelautomatiskKravvurdering.Resultat,
        journalpostId: JournalpostId,
    ): KravVurdering = resultat.systemvurderinger.single { it.journalpostId == journalpostId }

    private fun søknad(id: String, dato: LocalDate) = DelautomatiskKravvurdering.Søknad(
        journalpostId = JournalpostId(id),
        mottattDato = dato,
    )

    private fun krav(
        dato: LocalDate,
        journalpostId: JournalpostId = JournalpostId("K-${dato.dayOfMonth}-${dato.monthValue}"),
        vurdertAv: Bruker = saksbehandler,
        vurdertIBehandling: BehandlingId = forrigeBehandlingId,
        overstyrMuligRettFra: OverstyrMuligRettFra? = null,
    ) = RelevantSøknadKrav(
        referanse = Kravreferanse.ny(),
        journalpostId = journalpostId,
        vurdertAv = vurdertAv,
        begrunnelse = "Krav",
        vurdertIBehandling = vurdertIBehandling,
        opprettet = tidspunkt,
        søknadsdato = Søknadsdato(dato, SøknadsdatoÅrsak.SøknadMottatt, "Mottatt"),
        overstyrMuligRettFra = overstyrMuligRettFra,
        muligRettFra = dato,
    )

    private fun avslag(krav: RelevantSøknadKrav) = Avslag11_27Vurdering(
        referanse = krav.referanse,
        vurdertIBehandling = behandlingId,
        opprettet = tidspunkt,
        vurdertAv = saksbehandler,
        begrunnelse = "Avslag",
        harAnnenFullYtelse = false,
        skalAvslås1127 = true,
    )
}
