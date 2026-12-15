package no.nav.aap.behandlingsflyt.behandling.vilkaarsoppsummering

import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.sakogbehandling.Ident
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.PersoninfoBulkGateway
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.adapters.Personinfo
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate

class BarnePersoninfoMapperTest {
    private var oppslag = 0
    private var feiler = false
    private val gateway = object : PersoninfoBulkGateway {
        override fun hentPersoninfoForIdenter(identer: List<Ident>): List<Personinfo> {
            oppslag++
            check(!feiler) { "Oppslag utilgjengelig" }
            return identer.map { Personinfo(it, LocalDate.of(2018, 3, 12), null, "Kari", null, "Nordmann") }
        }
    }

    @Test
    fun `fyller inn navn og fødselsdato for alle barn i ett oppslag`() {
        val resultat = listOf(behov(barn("111"), barn("222"))).medBarnePersoninfo(gateway)

        val innhold = resultat.single().vurderinger.map { it.innhold as BarnetilleggInnhold }
        assertThat(oppslag).isEqualTo(1)
        assertThat(innhold.map { it.navn }).containsOnly("Kari Nordmann")
        assertThat(innhold.map { it.fødselsdato }).containsOnly(LocalDate.of(2018, 3, 12))
        assertThat(innhold.map { it.ident }).containsExactly("111", "222")
    }

    @Test
    fun `slår ikke opp barn som allerede har navn og fødselsdato`() {
        val kjent = barn("111", navn = "Ola Nordmann", fødselsdato = LocalDate.of(2019, 1, 1))

        val resultat = listOf(behov(kjent)).medBarnePersoninfo(gateway)

        assertThat(oppslag).isZero()
        assertThat((resultat.single().vurderinger.single().innhold as BarnetilleggInnhold).navn).isEqualTo("Ola Nordmann")
    }

    @Test
    fun `beholder barnet med ident når oppslaget feiler`() {
        feiler = true

        val resultat = listOf(behov(barn("111"))).medBarnePersoninfo(gateway)

        val innhold = resultat.single().vurderinger.single().innhold as BarnetilleggInnhold
        assertThat(innhold.ident).isEqualTo("111")
        assertThat(innhold.navn).isNull()
    }

    private fun barn(ident: String, navn: String? = null, fødselsdato: LocalDate? = null) =
        BarnetilleggInnhold("Begrunnelse", true, null, ident, navn, fødselsdato, false)

    private fun behov(vararg barn: BarnetilleggInnhold) = AvklaringsbehovVurderinger(
        Definisjon.AVKLAR_BARNETILLEGG.kode,
        barn.map { Periodevurdering(LocalDate.of(2025, 1, 1), null, null, it, true, null, emptyList()) }
    )
}
