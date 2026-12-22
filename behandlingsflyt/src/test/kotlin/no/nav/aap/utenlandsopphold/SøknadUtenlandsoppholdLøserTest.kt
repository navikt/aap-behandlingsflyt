package no.nav.aap.utenlandsopphold

import java.time.LocalDate
import kotlin.random.Random
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.AvklaringsbehovKontekst
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løser.SøknadUtenlandsoppholdLøser
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løsning.SøknadUtenlandsoppholdLøsning
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løsning.SlettetUtenlandsoppholdDto
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løsning.UtenlandsoppholdDto
import no.nav.aap.behandlingsflyt.kontrakt.behandling.TypeBehandling
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.VurderingsbehovMedPeriode
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.VurderingsbehovOgÅrsak
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.ÅrsakTilOpprettelse
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.FlytKontekst
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.Vurderingsbehov
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.SakId
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryBehandlingRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemorySøknadOmUtenlandsoppholdRepository
import no.nav.aap.komponenter.httpklient.exception.UgyldigForespørselException
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Bruker
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class SøknadUtenlandsoppholdLøserTest {
    private val repository = InMemorySøknadOmUtenlandsoppholdRepository
    private val løser = SøknadUtenlandsoppholdLøser(repository, InMemoryBehandlingRepository)
    private val sakId = SakId(Random.nextLong())
    private val behandling1 = opprettBehandling(null, ÅrsakTilOpprettelse.SØKNAD_UTENLANDSOPPHOLD)
    private val behandling2 = opprettBehandling(behandling1, ÅrsakTilOpprettelse.MANUELL_OPPRETTELSE)

    @Test
    fun `første vurdering lagrer opphold og begrunnelse med saksbehandler og behandling`() {
        løs(behandling1, null, "Z1", godkjente = listOf(opphold("SWE", 1, 10)), underkjente = listOf(opphold("DNK", 20, 25)))

        val grunnlag = repository.hentHvisEksisterer(behandling1)!!
        assertThat(grunnlag.godkjente.single().periode).isEqualTo(periode(1, 10))
        assertThat(grunnlag.underkjente.single().land).isEqualTo("DNK")
        assertThat(grunnlag.alleOpphold()).allSatisfy {
            assertThat(it.vurdertAv).isEqualTo(Bruker("Z1"))
            assertThat(it.vurdertIBehandling).isEqualTo(behandling1)
        }
        assertThat(grunnlag.begrunnelser.single().begrunnelse).isEqualTo("begrunnelse Z1")
        assertThat(grunnlag.begrunnelser.single().utfall).isEqualTo(SøknadOmUtenlandsoppholdUtfall.DELVIS_GODKJENT)
        assertThat(grunnlag.erVurdertI(behandling1)).isTrue
    }

    @Test
    fun `ny behandling legger til opphold og beholder vedtatte opphold og begrunnelser uendret`() {
        løs(behandling1, null, "Z1", godkjente = listOf(opphold("SWE", 1, 10)))
        val vedtatt = repository.hentHvisEksisterer(behandling1)!!
        repository.kopier(behandling1, behandling2)

        løs(behandling2, behandling1, "Z2", godkjente = listOf(opphold("ESP", 15, 20)))

        val grunnlag = repository.hentHvisEksisterer(behandling2)!!
        assertThat(grunnlag.godkjente).hasSize(2)
        assertThat(grunnlag.godkjente.first()).isEqualTo(vedtatt.godkjente.single())
        assertThat(grunnlag.godkjente.last().vurdertAv).isEqualTo(Bruker("Z2"))
        assertThat(grunnlag.godkjente.last().vurdertIBehandling).isEqualTo(behandling2)
        assertThat(grunnlag.begrunnelser.map { it.vurdertIBehandling }).containsExactly(behandling1, behandling2)
        assertThat(repository.hentHvisEksisterer(behandling1)).isEqualTo(vedtatt)
    }

    @Test
    fun `ny innsending i samme behandling erstatter tidligere vurdering i behandlingen`() {
        løs(behandling1, null, "Z1", godkjente = listOf(opphold("SWE", 1, 10)))
        repository.kopier(behandling1, behandling2)
        løs(behandling2, behandling1, "Z2", godkjente = listOf(opphold("ESP", 15, 20)))

        løs(behandling2, behandling1, "Z3", underkjente = listOf(opphold("ITA", 15, 20)))

        val grunnlag = repository.hentHvisEksisterer(behandling2)!!
        assertThat(grunnlag.godkjente.map { it.land }).containsExactly("SWE")
        assertThat(grunnlag.underkjente.map { it.land }).containsExactly("ITA")
        assertThat(grunnlag.begrunnelser.map { it.begrunnelse }).containsExactly("begrunnelse Z1", "begrunnelse Z3")
        assertThat(grunnlag.begrunnelser.map { it.utfall })
            .containsExactly(SøknadOmUtenlandsoppholdUtfall.GODKJENT, SøknadOmUtenlandsoppholdUtfall.UNDERKJENT)
    }

    @Test
    fun `nytt opphold som overlapper vedtatt opphold gir feil og lagrer ingenting`() {
        løs(behandling1, null, "Z1", godkjente = listOf(opphold("SWE", 1, 10)))
        repository.kopier(behandling1, behandling2)

        assertThrows<UgyldigForespørselException> {
            løs(behandling2, behandling1, "Z2", godkjente = listOf(opphold("SWE", 10, 12)))
        }
        assertThat(repository.hentHvisEksisterer(behandling2)!!.erVurdertI(behandling2)).isFalse
    }

    @Test
    fun `tom til og med før fra og med gir feil`() {
        assertThrows<UgyldigForespørselException> {
            løs(behandling1, null, "Z1", godkjente = listOf(UtenlandsoppholdDto("SWE", dato(10), dato(1))))
        }
    }

    @Test
    fun `skal ikke vurderes beholder vedtatte opphold og lagrer begrunnelsen på grunnlaget`() {
        løs(behandling1, null, "Z1", godkjente = listOf(opphold("SWE", 1, 10)))
        val vedtatt = repository.hentHvisEksisterer(behandling1)!!
        repository.kopier(behandling1, behandling2)
        løs(behandling2, behandling1, "Z2", godkjente = listOf(opphold("DNK", 20, 25)))

        val resultat = løs(behandling2, behandling1, "Z2", utfall = SøknadOmUtenlandsoppholdUtfall.SKAL_IKKE_VURDERES)

        val grunnlag = repository.hentHvisEksisterer(behandling2)!!
        assertThat(grunnlag.godkjente).isEqualTo(vedtatt.godkjente)
        assertThat(grunnlag.underkjente).isEqualTo(vedtatt.underkjente)
        assertThat(grunnlag.erVurdertI(behandling2)).isTrue
        assertThat(grunnlag.begrunnelser.last().utfall).isEqualTo(SøknadOmUtenlandsoppholdUtfall.SKAL_IKKE_VURDERES)
        assertThat(resultat.begrunnelse).isEqualTo("begrunnelse Z2")
    }

    @Test
    fun `endring sletter vedtatt opphold, legger til ny versjon og beholder uendrede vedtatte opphold`() {
        løs(behandling1, null, "Z1", godkjente = listOf(opphold("SWE", 1, 10), opphold("DNK", 20, 25)))
        val uendret = repository.hentHvisEksisterer(behandling1)!!.godkjente.first()
        repository.kopier(behandling1, behandling2)

        løs(
            behandling2,
            behandling1,
            "Z2",
            underkjente = listOf(opphold("DNK", 21, 26)),
            slettede = listOf(slett("DNK", 20, 25)),
            utfall = SøknadOmUtenlandsoppholdUtfall.ENDRET,
        )

        val grunnlag = repository.hentHvisEksisterer(behandling2)!!
        assertThat(grunnlag.godkjente).containsExactly(uendret)
        val endret = grunnlag.underkjente.single()
        assertThat(endret.periode).isEqualTo(periode(21, 26))
        assertThat(endret.vurdertAv).isEqualTo(Bruker("Z2"))
        assertThat(endret.vurdertIBehandling).isEqualTo(behandling2)
        assertThat(grunnlag.begrunnelser.last().utfall).isEqualTo(SøknadOmUtenlandsoppholdUtfall.ENDRET)
    }

    @Test
    fun `sletting av underkjent opphold beholder godkjent opphold med samme fom`() {
        løs(
            behandling1, null, "Z1",
            godkjente = listOf(opphold("SWE", 1, 10)),
            underkjente = listOf(opphold("ALB", 1, 10)),
        )
        repository.kopier(behandling1, behandling2)

        løs(
            behandling2, behandling1, "Z2",
            slettede = listOf(slett("ALB", 1, 10, godkjent = false)),
            utfall = SøknadOmUtenlandsoppholdUtfall.ENDRET,
        )

        val grunnlag = repository.hentHvisEksisterer(behandling2)!!
        assertThat(grunnlag.godkjente.map { it.land }).containsExactly("SWE")
        assertThat(grunnlag.underkjente).isEmpty()
    }

    @Test
    fun `ny innsending i samme behandling kan angre en sletting`() {
        løs(behandling1, null, "Z1", godkjente = listOf(opphold("SWE", 1, 10)))
        val vedtatt = repository.hentHvisEksisterer(behandling1)!!
        repository.kopier(behandling1, behandling2)
        løs(behandling2, behandling1, "Z2", slettede = listOf(slett("SWE", 1, 10)), utfall = SøknadOmUtenlandsoppholdUtfall.ENDRET)
        assertThat(repository.hentHvisEksisterer(behandling2)!!.godkjente).isEmpty()

        løs(behandling2, behandling1, "Z2", godkjente = listOf(opphold("ESP", 15, 20)))

        assertThat(repository.hentHvisEksisterer(behandling2)!!.godkjente.first()).isEqualTo(vedtatt.godkjente.single())
    }

    @Test
    fun `endring avvises i behandling opprettet fra søknad`() {
        løs(behandling1, null, "Z1", godkjente = listOf(opphold("SWE", 1, 10)))
        val søknad = opprettBehandling(behandling1, ÅrsakTilOpprettelse.SØKNAD_UTENLANDSOPPHOLD)
        repository.kopier(behandling1, søknad)

        assertThrows<UgyldigForespørselException> {
            løs(søknad, behandling1, "Z2", slettede = listOf(slett("SWE", 1, 10)), utfall = SøknadOmUtenlandsoppholdUtfall.ENDRET)
        }
        assertThat(repository.hentHvisEksisterer(søknad)!!.erVurdertI(søknad)).isFalse
    }

    private fun opprettBehandling(forrige: BehandlingId?, årsak: ÅrsakTilOpprettelse) =
        InMemoryBehandlingRepository.opprettBehandling(
            sakId,
            TypeBehandling.Utenlandsopphold,
            forrige,
            VurderingsbehovOgÅrsak(
                vurderingsbehov = listOf(VurderingsbehovMedPeriode(Vurderingsbehov.SØKNAD_UTENLANDSOPPHOLD)),
                årsak = årsak,
            ),
        ).id

    private fun løs(
        behandlingId: BehandlingId,
        forrige: BehandlingId?,
        saksbehandler: String,
        godkjente: List<UtenlandsoppholdDto> = emptyList(),
        underkjente: List<UtenlandsoppholdDto> = emptyList(),
        slettede: List<SlettetUtenlandsoppholdDto> = emptyList(),
        utfall: SøknadOmUtenlandsoppholdUtfall = when {
            godkjente.isNotEmpty() && underkjente.isNotEmpty() -> SøknadOmUtenlandsoppholdUtfall.DELVIS_GODKJENT
            underkjente.isNotEmpty() -> SøknadOmUtenlandsoppholdUtfall.UNDERKJENT
            else -> SøknadOmUtenlandsoppholdUtfall.GODKJENT
        },
    ) = løser.løs(
        AvklaringsbehovKontekst(
            Bruker(saksbehandler),
            FlytKontekst(sakId, behandlingId, forrige, TypeBehandling.Utenlandsopphold)
        ),
        SøknadUtenlandsoppholdLøsning(
            nyeGodkjente = godkjente,
            nyeUnderkjente = underkjente,
            slettede = slettede,
            utfall = utfall,
            begrunnelse = "begrunnelse $saksbehandler",
        )
    )

    private fun opphold(land: String, fraDag: Int, tilDag: Int) = UtenlandsoppholdDto(land, dato(fraDag), dato(tilDag))
    private fun slett(land: String, fraDag: Int, tilDag: Int, godkjent: Boolean = true) =
        SlettetUtenlandsoppholdDto(godkjent, land, dato(fraDag), dato(tilDag))
    private fun periode(fraDag: Int, tilDag: Int) = Periode(dato(fraDag), dato(tilDag))
    private fun dato(dag: Int) = LocalDate.of(2026, 1, dag)
}
