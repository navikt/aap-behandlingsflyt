package no.nav.aap.behandlingsflyt.behandling.vilkaarsoppsummering

import com.fasterxml.jackson.databind.JsonNode
import no.nav.aap.behandlingsflyt.behandling.ansattinfo.AnsattInfo
import no.nav.aap.behandlingsflyt.behandling.ansattinfo.AnsattInfoGateway
import no.nav.aap.behandlingsflyt.behandling.ansattinfo.AnsattVisningsnavn
import no.nav.aap.behandlingsflyt.behandling.ansattinfo.Enhet
import no.nav.aap.behandlingsflyt.behandling.ansattinfo.EnhetGateway
import no.nav.aap.behandlingsflyt.behandling.ansattinfo.EnhetsType
import no.nav.aap.behandlingsflyt.behandling.vurdering.VurderingKilde
import no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt.Brudd
import no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt.Grunn
import no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt.Utfall
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.Hjemmel
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.klagebehandling.KlageInnstilling
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.test.januar
import no.nav.aap.komponenter.json.DefaultJsonMapper
import no.nav.aap.komponenter.verdityper.Bruker
import org.assertj.core.api.Assertions.assertThat
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.SykepengerGrunn
import org.junit.jupiter.api.Test

class VilkårsoppsummeringResponseMapperTest {
    private var ansattoppslag = 0
    private var enhetsoppslag = 0
    private var oppslagFeiler = false
    private var enhetsoppslagFeiler = false
    private val ansattGateway = object : AnsattInfoGateway {
        override fun hentAnsattInfo(navIdent: Bruker): AnsattInfo {
            ansattoppslag++
            check(!oppslagFeiler) { "Oppslag utilgjengelig" }
            return AnsattInfo(navIdent, "Test Saksbehandler", "1234")
        }

        override fun hentAnsatteVisningsnavn(navIdenter: List<Bruker>): List<AnsattVisningsnavn?> =
            error("Skal ikke brukes")
    }
    private val enhetGateway = object : EnhetGateway {
        override fun hentEnhet(enhetsnummer: String): Enhet {
            enhetsoppslag++
            check(!enhetsoppslagFeiler) { "Enhetsoppslag utilgjengelig" }
            return Enhet(enhetsnummer, "Nav Test", EnhetsType.LOKAL)
        }

        override fun hentAlleEnheter(): List<Enhet> = error("Skal ikke brukes")
    }

    @Test
    fun `slår opp samme ansvarlig en gang og bevarer dato for hver vurdering`() {
        val behov = avklaringsbehovVurderinger("Z123456")
        val periode = behov.vurderinger.single()
        val medHistorikk = behov.copy(vurderinger = listOf(periode.copy(
            tidligereVurderinger = listOf(
                TidligerePeriodevurdering(
                    null, null, null, TekstInnhold("Tidligere"),
                    VurdertAvIdent(Bruker("Z123456"), 1 januar 2026)
                )
            )
        )))

        val resultat = listOf(medHistorikk).tilResponse(ansattGateway, enhetGateway)
            .avklaringsbehov.single().vurderinger.single()
        assertThat(ansattoppslag).isEqualTo(1)
        assertThat(enhetsoppslag).isEqualTo(1)
        assertThat(resultat.vurdertAv?.dato).isEqualTo(2 januar 2026)
        assertThat(resultat.tidligereVurderinger.single().vurdertAv?.dato).isEqualTo(1 januar 2026)
        assertThat(resultat.vurdertAv?.ansattnavn).isEqualTo("Test Saksbehandler")
        assertThat(resultat.vurdertAv?.enhetsnavn).isEqualTo("Nav Test")
        assertThat(resultat.vurdertAv?.kilde).isEqualTo(VurderingKilde.SAKSBEHANDLER)
    }

    @Test
    fun `kvalitetssikrer og beslutter deler oppslag med vurdert av`() {
        val behov = avklaringsbehovVurderinger("Z123456").copy(
            kvalitetssikretAv = VurdertAvIdent(Bruker("Z123456"), 3 januar 2026),
            besluttetAv = VurdertAvIdent(Bruker("Z999999"), 4 januar 2026, erRetur = true)
        )

        val resultat = listOf(behov).tilResponse(ansattGateway, enhetGateway).avklaringsbehov.single()

        assertThat(ansattoppslag).isEqualTo(2)
        assertThat(resultat.kvalitetssikretAv?.dato).isEqualTo(3 januar 2026)
        assertThat(resultat.kvalitetssikretAv?.ansattnavn).isEqualTo("Test Saksbehandler")
        assertThat(resultat.besluttetAv?.erRetur).isTrue()
    }

    @Test
    fun `systemkilder bruker ikke ansattoppslag`() {
        val resultat = listOf(avklaringsbehovVurderinger("Kelvin"), avklaringsbehovVurderinger("ArenaMigrering"))
            .tilResponse(ansattGateway, enhetGateway)

        assertThat(resultat.avklaringsbehov.map { it.vurderinger.single().vurdertAv?.kilde })
            .containsExactly(VurderingKilde.AUTOMATISK, VurderingKilde.MIGRERT_FRA_ARENA)
        assertThat(ansattoppslag).isZero()
        assertThat(enhetsoppslag).isZero()
    }

    @Test
    fun `oppslagsfeil gir ident og dato uten navn og enhet`() {
        oppslagFeiler = true
        val resultat = listOf(avklaringsbehovVurderinger("Z123456")).tilResponse(ansattGateway, enhetGateway)
            .avklaringsbehov.single().vurderinger.single().vurdertAv

        assertThat(resultat?.ident).isEqualTo("Z123456")
        assertThat(resultat?.dato).isEqualTo(2 januar 2026)
        assertThat(resultat?.ansattnavn).isNull()
        assertThat(resultat?.enhetsnavn).isNull()
    }

    @Test
    fun `manglende ansvarlig gir null uten oppslag`() {
        val behov = avklaringsbehovVurderinger("Z123456")
        val resultat = listOf(behov.copy(vurderinger = listOf(behov.vurderinger.single().copy(vurdertAv = null))))
            .tilResponse(ansattGateway, enhetGateway)

        assertThat(resultat.avklaringsbehov.single().vurderinger.single().vurdertAv).isNull()
        assertThat(ansattoppslag).isZero()
        assertThat(enhetsoppslag).isZero()
    }

    @Test
    fun `beholder ansattnavnet når enhetsoppslaget feiler`() {
        enhetsoppslagFeiler = true
        val ansvarlig = listOf(avklaringsbehovVurderinger("Z123456")).tilResponse(ansattGateway, enhetGateway)
            .avklaringsbehov.single().vurderinger.single().vurdertAv

        assertThat(ansvarlig?.ansattnavn).isEqualTo("Test Saksbehandler")
        assertThat(ansvarlig?.enhetsnavn).isNull()
    }

    @Test
    fun `serialiserer innhold med type per avklaringsbehov`() {
        val behov = avklaringsbehovVurderinger("Z123456")
        val bistand = BistandInnhold("Bistand", true, false, null, null, null)
        val sykepenger = SykepengeerstatningInnhold("Sykepenger", false, SykepengerGrunn.SAMME_SYKDOM_INNEN_ETT_AAR)
        val resultat = listOf(
            behov,
            behov.copy(vurderinger = listOf(behov.vurderinger.single().copy(innhold = bistand))),
            behov.copy(vurderinger = listOf(behov.vurderinger.single().copy(innhold = sykepenger)))
        ).tilResponse(ansattGateway, enhetGateway)
        val lest = DefaultJsonMapper.fromJson<JsonNode>(DefaultJsonMapper.toJson(resultat))

        assertThat(lest.at("/avklaringsbehov/0/vurderinger/0/innhold/type").asText()).isEqualTo("TekstInnhold")
        assertThat(lest.at("/avklaringsbehov/1/vurderinger/0/innhold/type").asText()).isEqualTo("BistandInnhold")
        assertThat(lest.at("/avklaringsbehov/1/vurderinger/0/innhold/erBehovForAktivBehandling").asBoolean()).isTrue()
        assertThat(lest.at("/avklaringsbehov/2/vurderinger/0/innhold/type").asText()).isEqualTo("SykepengeerstatningInnhold")
        assertThat(lest.at("/avklaringsbehov/2/vurderinger/0/innhold/grunn").asText()).isEqualTo("SAMME_SYKDOM_INNEN_ETT_AAR")
    }

    @Test
    fun `serialiserer type for innholdet til klage og aktivitetsplikt`() {
        val behov = avklaringsbehovVurderinger("Z123456")
        val innhold = listOf(
            FormkravInnhold("Formkrav", true, true, null, true, true),
            KlagevurderingKontorInnhold(
                "Kontor", null, KlageInnstilling.OPPRETTHOLD, listOf(Hjemmel.FOLKETRYGDLOVEN_11_5), emptyList()
            ),
            KlagevurderingNayInnhold(
                "Nay", "Notat", KlageInnstilling.OMGJØR, emptyList(), listOf(Hjemmel.FOLKETRYGDLOVEN_11_5)
            ),
            Aktivitetsplikt11_7Innhold("11-7", false, Utfall.STANS, false),
            Aktivitetsplikt11_9Innhold("11-9", 3 januar 2026, Grunn.RIMELIG_GRUNN, Brudd.IKKE_MØTT_TIL_MØTE)
        )
        val resultat = innhold.map { behov.copy(vurderinger = listOf(behov.vurderinger.single().copy(innhold = it))) }
            .tilResponse(ansattGateway, enhetGateway)
        val lest = DefaultJsonMapper.fromJson<JsonNode>(DefaultJsonMapper.toJson(resultat))

        assertThat(lest["avklaringsbehov"].map { it.at("/vurderinger/0/innhold/type").asText() }).containsExactly(
            "FormkravInnhold", "KlagevurderingKontorInnhold", "KlagevurderingNayInnhold",
            "Aktivitetsplikt11_7Innhold", "Aktivitetsplikt11_9Innhold"
        )
        assertThat(lest.at("/avklaringsbehov/1/vurderinger/0/innhold/innstilling").asText()).isEqualTo("OPPRETTHOLD")
        assertThat(lest.at("/avklaringsbehov/3/vurderinger/0/innhold/utfall").asText()).isEqualTo("STANS")
        assertThat(lest.at("/avklaringsbehov/4/vurderinger/0/innhold/dato").asText()).isEqualTo("2026-01-03")
    }

    @Test
    fun `serialiserer kode og datoer uten tittel og uten å eksponere innhold i toString`() {
        val resultat = listOf(avklaringsbehovVurderinger("Z123456")).tilResponse(ansattGateway, enhetGateway)
        val json = DefaultJsonMapper.toJson(resultat)
        val lest = DefaultJsonMapper.fromJson<JsonNode>(json)

        assertThat(lest.at("/avklaringsbehov/0/avklaringsbehovKode").asText()).isEqualTo("5003")
        assertThat(lest.at("/avklaringsbehov/0/vurderinger/0/vurdertAv/dato").asText()).isEqualTo("2026-01-02")
        assertThat(json).doesNotContain("\"tittel\"")
        assertThat(resultat.toString()).doesNotContain("Test Saksbehandler", "Z123456", "Begrunnelse")
        assertThat(resultat.avklaringsbehov.single().vurderinger.single().toString()).doesNotContain("Begrunnelse")
    }

    private fun avklaringsbehovVurderinger(ident: String) = AvklaringsbehovVurderinger(
        Definisjon.AVKLAR_SYKDOM.kode,
        listOf(
            Periodevurdering(
                null, null, null, TekstInnhold("Begrunnelse"), true,
                VurdertAvIdent(Bruker(ident), 2 januar 2026), emptyList()
            )
        )
    )
}
