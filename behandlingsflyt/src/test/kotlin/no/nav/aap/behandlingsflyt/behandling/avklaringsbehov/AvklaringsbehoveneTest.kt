package no.nav.aap.behandlingsflyt.behandling.avklaringsbehov

import no.nav.aap.behandlingsflyt.help.opprettInMemorySakOgBehandling
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Status
import no.nav.aap.behandlingsflyt.kontrakt.steg.StegType
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.test.april
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryAvklaringsbehovRepository
import no.nav.aap.behandlingsflyt.test.januar
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Bruker
import no.nav.aap.komponenter.verdityper.Tid
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate
import kotlin.test.assertFailsWith

class AvklaringsbehoveneTest {
    private val avklaringsbehovRepository = InMemoryAvklaringsbehovRepository

    @Test
    fun `skal gjenåpne avbrutt overstyringsbehov uten å legge til duplikater`() {
        val (_, behandling) = opprettInMemorySakOgBehandling()
        val avklaringsbehovene = Avklaringsbehovene(avklaringsbehovRepository, behandling.id)
        val definisjon = Definisjon.MANUELL_OVERSTYRING_LOVVALG
        val bruker = Bruker("Z123456")

        avklaringsbehovene.leggTilOverstyringHvisMangler(definisjon, bruker)
        val opprinneligBehov = requireNotNull(avklaringsbehovene.hentBehovForDefinisjon(definisjon))
        avklaringsbehovene.avbryt(definisjon)
        assertThat(avklaringsbehovene.hentBehovForDefinisjon(definisjon)?.aktivHistorikk).isEmpty()

        avklaringsbehovene.leggTilOverstyringHvisMangler(definisjon, bruker)
        avklaringsbehovene.leggTilOverstyringHvisMangler(definisjon, bruker)

        val gjenåpnetBehov = avklaringsbehovene.alle().single()
        assertThat(gjenåpnetBehov.id).isEqualTo(opprinneligBehov.id)
        assertThat(gjenåpnetBehov.historikk.map { it.status })
            .containsExactly(Status.OPPRETTET, Status.AVBRUTT, Status.OPPRETTET)
        assertThat(gjenåpnetBehov.aktivHistorikk.map { it.status }).containsExactly(Status.OPPRETTET)
        assertThat(gjenåpnetBehov.aktivHistorikk.single().endretAv).isEqualTo(bruker)
    }

    @Test
    fun `skal gjenåpne avbrutt frivillig behov uten å legge til duplikater`() {
        val (_, behandling) = opprettInMemorySakOgBehandling()
        val avklaringsbehovene = Avklaringsbehovene(avklaringsbehovRepository, behandling.id)
        val definisjon = Definisjon.ETABLERING_EGEN_VIRKSOMHET
        val bruker = Bruker("Z123456")
        val legacyFrivillige = Definisjon.legacyAutomatiskFrivillgeAvklaringsbehov

        avklaringsbehovene.leggTilFrivilligHvisMangler(definisjon, bruker, legacyFrivillige)
        val opprinneligBehov = requireNotNull(avklaringsbehovene.hentBehovForDefinisjon(definisjon))
        avklaringsbehovene.avbryt(definisjon)
        assertThat(avklaringsbehovene.hentBehovForDefinisjon(definisjon)?.aktivHistorikk).isEmpty()

        avklaringsbehovene.leggTilFrivilligHvisMangler(definisjon, bruker, legacyFrivillige)
        avklaringsbehovene.leggTilFrivilligHvisMangler(definisjon, bruker, legacyFrivillige)

        val gjenåpnetBehov = avklaringsbehovene.alle().single()
        assertThat(gjenåpnetBehov.id).isEqualTo(opprinneligBehov.id)
        assertThat(gjenåpnetBehov.historikk.map { it.status })
            .containsExactly(Status.OPPRETTET, Status.AVBRUTT, Status.OPPRETTET)
        assertThat(gjenåpnetBehov.aktivHistorikk.map { it.status }).containsExactly(Status.OPPRETTET)
        assertThat(gjenåpnetBehov.aktivHistorikk.single().endretAv).isEqualTo(bruker)
    }

    @Test
    fun `skal kunne legge til nytt avklaringsbehov`() {
        val avklaringsbehovene = Avklaringsbehovene(avklaringsbehovRepository, BehandlingId(5))
        val avklaringsbehov = Avklaringsbehov(
            definisjon = Definisjon.AVKLAR_SYKDOM,
            funnetISteg = StegType.AVKLAR_SYKDOM,
            id = 1L,
            kreverToTrinn = null
        )
        avklaringsbehovene.leggTil(
            avklaringsbehov.definisjon, avklaringsbehov.funnetISteg, null, null, null
        )

        assertThat(avklaringsbehovene.alle()).hasSize(1)
    }

    @Test
    fun `skal ikke legge til duplikate avklaringsbehov`() {
        val avklaringsbehovene = Avklaringsbehovene(avklaringsbehovRepository, BehandlingId(6))
        val avklaringsbehov = Avklaringsbehov(
            definisjon = Definisjon.AVKLAR_SYKDOM,
            funnetISteg = StegType.AVKLAR_SYKDOM,
            id = 1L,
            kreverToTrinn = null
        )
        avklaringsbehovene.leggTil(
            avklaringsbehov.definisjon, avklaringsbehov.funnetISteg, null, null, null
        )
        val avklaringsbehov1 = Avklaringsbehov(
            definisjon = Definisjon.AVKLAR_SYKDOM,
            funnetISteg = StegType.AVKLAR_SYKDOM,
            id = 1L,
            kreverToTrinn = null
        )
        avklaringsbehovene.leggTil(
            avklaringsbehov1.definisjon, avklaringsbehov1.funnetISteg, null, null, null
        )

        assertThat(avklaringsbehovene.alle()).hasSize(1)
    }

    @Test
    fun `skal løse avklaringsbehov`() {
        val avklaringsbehovene = Avklaringsbehovene(avklaringsbehovRepository, BehandlingId(8))
        val avklaringsbehov = Avklaringsbehov(
            definisjon = Definisjon.AVKLAR_SYKDOM,
            funnetISteg = StegType.AVKLAR_SYKDOM,
            id = 1L,
            kreverToTrinn = null
        )
        avklaringsbehovene.leggTil(avklaringsbehov.definisjon, avklaringsbehov.funnetISteg, null, null, null)

        assertThat(avklaringsbehov.erÅpent()).isTrue

        avklaringsbehovene.løsAvklaringsbehov(
            Definisjon.AVKLAR_SYKDOM,
            begrunnelse = "Derfor",
            endretAv = Bruker("Meg")
        )

        assertThat(avklaringsbehovene.hentBehovForDefinisjon(Definisjon.AVKLAR_SYKDOM)!!.erÅpent()).isFalse()
    }

    @Test
    fun `forsøk på å løse et avklaringsbehov som ikke finnes skal gi exception`() {
        val avklaringsbehovene = Avklaringsbehovene(avklaringsbehovRepository, BehandlingId(5))
        val avklaringsbehov = Avklaringsbehov(
            definisjon = Definisjon.AVKLAR_SYKDOM,
            funnetISteg = StegType.AVKLAR_SYKDOM,
            id = 1L,
            kreverToTrinn = null
        )
        avklaringsbehovene.leggTil(avklaringsbehov.definisjon, avklaringsbehov.funnetISteg, null, null, null)

        assertThat(avklaringsbehov.erÅpent()).isTrue

        assertFailsWith<NoSuchElementException>(
            message = "Collection contains no element matching the predicate.",
            block = {
                avklaringsbehovene.løsAvklaringsbehov(
                    Definisjon.MANUELT_SATT_PÅ_VENT,
                    begrunnelse = "Derfor",
                    endretAv = Bruker("Meg")
                )
            }
        )
    }

    @Test
    fun `skal returnere alle åpne avklaringsbehov`() {
        val avklaringsbehovene = Avklaringsbehovene(avklaringsbehovRepository, BehandlingId(599))
        val avklaringsbehov = Avklaringsbehov(
            definisjon = Definisjon.AVKLAR_SYKDOM,
            funnetISteg = StegType.AVKLAR_SYKDOM,
            id = 1L,
            kreverToTrinn = null
        )
        avklaringsbehovene.leggTil(
            avklaringsbehov.definisjon, avklaringsbehov.funnetISteg, null, null, null
        )
        val avklaringsbehov1 = Avklaringsbehov(
            definisjon = Definisjon.FATTE_VEDTAK,
            funnetISteg = StegType.FATTE_VEDTAK,
            id = 1L,
            kreverToTrinn = null
        )
        avklaringsbehovene.leggTil(
            avklaringsbehov1.definisjon, avklaringsbehov1.funnetISteg, null, null, null
        )

        assertThat(avklaringsbehovene.måLøses()).hasSize(2)

        avklaringsbehovene.løsAvklaringsbehov(
            Definisjon.AVKLAR_SYKDOM,
            begrunnelse = "Derfor",
            endretAv = Bruker("Meg")
        )

        assertThat(avklaringsbehovene.måLøses()).hasSize(1)
    }

    @Test
    fun `skal kunne oppdatere perioder avklaringsbehovet gjelder`() {
        val avklaringsbehovene = Avklaringsbehovene(avklaringsbehovRepository, BehandlingId(599))
        val avklaringsbehov = Avklaringsbehov(
            definisjon = Definisjon.AVKLAR_SYKDOM,
            funnetISteg = StegType.AVKLAR_SYKDOM,
            id = 1L,
            kreverToTrinn = null,
        )
        val gamlePerioder = setOf(
            Periode(1 januar 2021, Tid.MAKS),
        )
        avklaringsbehovene.leggTil(
            avklaringsbehov.definisjon,
            avklaringsbehov.funnetISteg,
            perioderSomIkkeErTilstrekkeligVurdert = gamlePerioder,
            perioderVedtaketBehøverVurdering = gamlePerioder,
            perioderVilkåretErRelevant = gamlePerioder
        )

        assertThat(avklaringsbehovene.måLøses()).hasSize(1)
        assertThat(
            avklaringsbehovene.hentBehovForDefinisjon(Definisjon.AVKLAR_SYKDOM)?.perioderVedtaketBehøverVurdering()
        )
            .isEqualTo(gamlePerioder)
        assertThat(avklaringsbehovene.hentBehovForDefinisjon(Definisjon.AVKLAR_SYKDOM)?.perioderVilkåretErRelevant())
            .isEqualTo(gamlePerioder)

        val nyePerioder = setOf(
            Periode(1 januar 2021, 1 april 2022),
            Periode(10 april 2022, Tid.MAKS)
        )
        avklaringsbehovene.oppdaterPerioder(Definisjon.AVKLAR_SYKDOM, nyePerioder, nyePerioder, nyePerioder, null)

        assertThat(avklaringsbehovene.måLøses()).hasSize(1)
        assertThat(
            avklaringsbehovene.hentBehovForDefinisjon(Definisjon.AVKLAR_SYKDOM)?.perioderVedtaketBehøverVurdering()
        )
            .isEqualTo(nyePerioder)
        assertThat(
            avklaringsbehovene.hentBehovForDefinisjon(Definisjon.AVKLAR_SYKDOM)?.perioderSomIkkeErTilstrekkeligVurdert()
        )
            .isEqualTo(nyePerioder)
        assertThat(avklaringsbehovene.hentBehovForDefinisjon(Definisjon.AVKLAR_SYKDOM)?.perioderVilkåretErRelevant())
            .isEqualTo(nyePerioder)

    }

    @Test
    fun `skal kunne oppdatere frist på legeerklæring-ventebehov`() {
        val avklaringsbehovene = Avklaringsbehovene(avklaringsbehovRepository, BehandlingId(5))
        avklaringsbehovene.leggTilVentebehovForBestillLegeerklæring(
            bruker = Bruker("Meg"),
            funnetISteg = StegType.AVKLAR_SYKDOM,
            frist = LocalDate.now().plusWeeks(2),
        )
        var legeerklæringAvklaringsbehov = avklaringsbehovene.hentBehovForDefinisjon(Definisjon.BESTILL_LEGEERKLÆRING)
        assertThat(legeerklæringAvklaringsbehov?.frist()).isEqualTo(LocalDate.now().plusWeeks(2))

        // ny bestilling med senere frist
        avklaringsbehovene.leggTilVentebehovForBestillLegeerklæring(
            bruker = Bruker("Deg"),
            funnetISteg = StegType.AVKLAR_SYKDOM,
            frist = LocalDate.now().plusWeeks(4),
        )
        legeerklæringAvklaringsbehov = avklaringsbehovene.hentBehovForDefinisjon(Definisjon.BESTILL_LEGEERKLÆRING)
        assertThat(legeerklæringAvklaringsbehov?.historikk).hasSize(2)
        assertThat(legeerklæringAvklaringsbehov?.frist()).isEqualTo(LocalDate.now().plusWeeks(4))
    }

    @Test
    fun `beslutters godkjenning beholder kvalitetssikringen, men ny løsning fra saksbehandler gjør det ikke`() {
        val (_, behandling) = opprettInMemorySakOgBehandling()
        val avklaringsbehovene = Avklaringsbehovene(avklaringsbehovRepository, behandling.id)
        val definisjon = Definisjon.AVKLAR_SYKDOM
        val bruker = Bruker("Z123456")

        avklaringsbehovene.leggTil(definisjon, StegType.AVKLAR_SYKDOM, null, null, null)
        avklaringsbehovene.løsAvklaringsbehov(definisjon, "løst", bruker)
        avklaringsbehovene.vurderKvalitet(definisjon, godkjent = true, begrunnelse = "ok", vurdertAv = bruker)
        avklaringsbehovene.vurderTotrinn(definisjon, godkjent = true, begrunnelse = "ok", vurdertAv = bruker)

        val godkjent = avklaringsbehovene.hentBehovForDefinisjon(definisjon)!!
        assertThat(godkjent.erTotrinnsVurdert()).isTrue()
        assertThat(godkjent.erKvalitetssikretUtenBeslutterGodkjenning()).isTrue()
        assertThat(avklaringsbehovene.harAvklaringsbehovSomKreverKvalitetssikringMenIkkeErGodkjent()).isFalse()

        avklaringsbehovene.løsAvklaringsbehov(definisjon, "endret", bruker)

        assertThat(avklaringsbehovene.hentBehovForDefinisjon(definisjon)!!.erKvalitetssikretUtenBeslutterGodkjenning())
            .isFalse()
        assertThat(avklaringsbehovene.harAvklaringsbehovSomKreverKvalitetssikringMenIkkeErGodkjent()).isTrue()
    }
}
