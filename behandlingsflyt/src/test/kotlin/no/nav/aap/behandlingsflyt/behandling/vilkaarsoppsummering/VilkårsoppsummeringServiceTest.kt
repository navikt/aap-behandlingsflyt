package no.nav.aap.behandlingsflyt.behandling.vilkaarsoppsummering

import no.nav.aap.bistandsbehov.Bistandsvurdering
import no.nav.aap.behandlingsflyt.SYSTEMBRUKER
import no.nav.aap.behandlingsflyt.behandling.vilkår.medlemskap.EØSLandEllerLandMedAvtale
import no.nav.aap.behandlingsflyt.behandling.samordning.Ytelse
import no.nav.aap.behandlingsflyt.behandling.underveis.regler.ÅrMedHverdager
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.ytelsevurdering.SamordningVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.ytelsevurdering.SamordningVurderingGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.ytelsevurdering.SamordningVurderingPeriode
import no.nav.aap.behandlingsflyt.faktagrunnlag.lovvalgmedlemskap.LovvalgDto
import no.nav.aap.behandlingsflyt.faktagrunnlag.lovvalgmedlemskap.ManuellVurderingForLovvalgMedlemskap
import no.nav.aap.behandlingsflyt.faktagrunnlag.lovvalgmedlemskap.MedlemskapDto
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.ArbeidsevneNedsattValg
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.Sykdomsvurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdomsvurderingbrev.SykdomsvurderingForBrev
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.institusjonsopphold.Institusjonsopphold
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.institusjonsopphold.InstitusjonsoppholdRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.institusjonsopphold.Institusjonstype
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.institusjonsopphold.Oppholdstype
import no.nav.aap.behandlingsflyt.test.februar
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.institusjon.HelseinstitusjonVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.samordning.refusjonskrav.TjenestepensjonRefusjonsKravVurderingRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.samordning.refusjonskrav.TjenestepensjonRefusjonskravVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.vedtakslengde.VedtakslengdeVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.vedtakslengde.VedtakslengdeÅrsak
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.vedtakslengde.Vedtakslengdeendringstype
import no.nav.aap.behandlingsflyt.help.opprettInMemorySak
import no.nav.aap.behandlingsflyt.integrasjon.createGatewayProvider
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.kontrakt.behandling.Status
import no.nav.aap.behandlingsflyt.kontrakt.behandling.TypeBehandling
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.Behandling
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.VurderingsbehovOgÅrsak
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.ÅrsakTilOpprettelse
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.institusjon.Soningsvurdering
import no.nav.aap.behandlingsflyt.test.AlleAvskruddUnleash
import no.nav.aap.behandlingsflyt.test.FakeUnleashBaseWithDefaultDisabled
import no.nav.aap.behandlingsflyt.test.desember
import no.nav.aap.behandlingsflyt.test.januar
import no.nav.aap.behandlingsflyt.test.november
import no.nav.aap.behandlingsflyt.test.mars
import no.nav.aap.behandlingsflyt.test.juli
import no.nav.aap.behandlingsflyt.test.juni
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryAvklaringsbehovRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryBehandlingRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryBistandRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryLovvalgMedlemskapRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemorySakRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemorySamordningVurderingRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemorySykdomRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemorySykdomsvurderingForBrevRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryVedtakslengdeRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.inMemoryRepositoryProvider
import no.nav.aap.behandlingsflyt.unleash.BehandlingsflytFeature
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Bruker
import no.nav.aap.komponenter.verdityper.Tid
import no.nav.aap.komponenter.verdityper.Prosent
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.format.DateTimeFormatter
import java.time.Instant
import java.time.LocalDateTime

class VilkårsoppsummeringServiceTest {
    private val service = VilkårsoppsummeringService(
        inMemoryRepositoryProvider, createGatewayProvider { register<AlleAvskruddUnleash>() }
    )
    private val serviceMedVedtakslengdeBeslutninger = VilkårsoppsummeringService(
        inMemoryRepositoryProvider, createGatewayProvider { register<VedtakslengdeBeslutningerPåskrudd>() }
    )
    private val saksbehandler = Bruker("Z123456")
    private val tidspunkt = Instant.parse("2026-01-02T10:00:00Z")

    @Test
    fun `utelater grunnlag uten manuelt løst totrinnsbehov`() {
        val behandling = nyBehandling()
        InMemoryBistandRepository.lagre(behandling.id, listOf(bistand(behandling)))

        assertThat(service.utled(behandling)).isEmpty()

        opprettBehov(behandling, Definisjon.AVKLAR_BISTANDSBEHOV, løs = false)
        assertThat(service.utled(behandling)).isEmpty()

        InMemoryAvklaringsbehovRepository.hentAvklaringsbehovene(behandling.id)
            .løsAvklaringsbehov(Definisjon.AVKLAR_BISTANDSBEHOV, "", saksbehandler)
        assertThat(service.utled(behandling)).hasSize(1)
    }

    @Test
    fun `viser flere perioder med ikke oppfylt og sammenslått begrunnelse i flytrekkefølge`() {
        val behandling = nyBehandling()
        opprettBehov(behandling, Definisjon.AVKLAR_BISTANDSBEHOV)
        opprettBehov(behandling, Definisjon.AVKLAR_SYKDOM)
        InMemoryBistandRepository.lagre(
            behandling.id,
            listOf(
                bistand(behandling).copy(tom = 30 juni 2026),
                bistand(behandling).copy(
                    fom = 1 juli 2026,
                    erBehovForAktivBehandling = false,
                    overgangBegrunnelse = "Begrunnelse for overgang"
                )
            )
        )
        InMemorySykdomRepository.lagre(behandling.id, listOf(sykdom(behandling)))

        val oppsummering = service.utled(behandling)
        assertThat(oppsummering.map { it.avklaringsbehovKode })
            .containsExactly(Definisjon.AVKLAR_SYKDOM.kode, Definisjon.AVKLAR_BISTANDSBEHOV.kode)
        val perioder = oppsummering.last().vurderinger
        assertThat(perioder.map { it.status })
            .containsExactly(VurderingStatus.OPPFYLT, VurderingStatus.IKKE_OPPFYLT)
        assertThat(perioder.first().tom).isEqualTo(30 juni 2026)
        assertThat(perioder.last().fom).isEqualTo(1 juli 2026)
        assertThat(perioder.last().tom).isNull()
        assertThat(perioder.last().innhold).isInstanceOf(BistandInnhold::class.java)
        assertThat((perioder.last().innhold as BistandInnhold).begrunnelse).isEqualTo("Bistand")
        assertThat((perioder.last().innhold as BistandInnhold).overgangBegrunnelse).isEqualTo("Begrunnelse for overgang")
        assertThat((oppsummering.first().vurderinger.single().innhold as SykdomInnhold).begrunnelse).isEqualTo("Sykdom")
        assertThat(perioder).allMatch { it.vurdertIDenneBehandlingen && it.tidligereVurderinger.isEmpty() }
        assertThat(perioder.first().vurdertAv).isEqualTo(VurdertAvIdent(saksbehandler, 2 januar 2026))
    }

    @Test
    fun `viser bare tidligere vurderinger fra forrige vedtatte behandling, ikke eldre`() {
        val første = nyBehandling()
        val andre = nyBehandling(første)
        val gjeldende = nyBehandling(andre)
        InMemoryBehandlingRepository.oppdaterBehandlingStatus(første.id, Status.AVSLUTTET)
        InMemoryBehandlingRepository.oppdaterBehandlingStatus(andre.id, Status.IVERKSETTES)

        val eldst = bistand(første).copy(begrunnelse = "Eldst", tom = 30 juni 2026)
        val nyere = bistand(andre).copy(
            begrunnelse = "Nyere", opprettet = tidspunkt.plusSeconds(60), tom = 30 juni 2026
        )
        val videreført = bistand(første).copy(fom = 1 juli 2026, begrunnelse = "Videreført")
        val ny = bistand(gjeldende).copy(
            tom = 30 juni 2026, begrunnelse = "Ny", opprettet = tidspunkt.plusSeconds(120)
        )
        InMemoryBistandRepository.lagre(første.id, listOf(eldst, videreført))
        InMemoryBistandRepository.lagre(andre.id, listOf(eldst, videreført, nyere))
        InMemoryBistandRepository.lagre(gjeldende.id, listOf(eldst, videreført, nyere, ny))
        opprettBehov(gjeldende, Definisjon.AVKLAR_BISTANDSBEHOV)

        val perioder = service.utled(gjeldende).single().vurderinger
        assertThat(perioder).hasSize(2)
        assertThat(perioder.first().vurdertIDenneBehandlingen).isTrue()
        assertThat(perioder.first().tidligereVurderinger.map { it.innhold.tekst() }).containsExactly("Nyere")
        assertThat(perioder.last().vurdertIDenneBehandlingen).isFalse()
        assertThat(perioder.last().tidligereVurderinger).isEmpty()
    }

    @Test
    fun `bruker forrige behandling også når den ikke er vedtatt, og ikke eldre`() {
        val eldreVedtatt = nyBehandling()
        InMemoryBehandlingRepository.oppdaterBehandlingStatus(eldreVedtatt.id, Status.AVSLUTTET)
        val eldre = bistand(eldreVedtatt).copy(begrunnelse = "Eldre vedtak")
        InMemoryBistandRepository.lagre(eldreVedtatt.id, listOf(eldre))
        val ikkeVedtatt = nyBehandling(eldreVedtatt)
        val gjeldende = nyBehandling(ikkeVedtatt)
        val senere = nyBehandling(gjeldende)
        InMemoryBehandlingRepository.oppdaterBehandlingStatus(senere.id, Status.AVSLUTTET)
        val gammel = bistand(ikkeVedtatt).copy(begrunnelse = "Ikke vedtatt")
        val fremtidig = bistand(senere).copy(begrunnelse = "Senere")
        val ny = bistand(gjeldende).copy(begrunnelse = "Ny", opprettet = tidspunkt.plusSeconds(120))
        InMemoryBistandRepository.lagre(ikkeVedtatt.id, listOf(gammel))
        InMemoryBistandRepository.lagre(senere.id, listOf(fremtidig))
        InMemoryBistandRepository.lagre(gjeldende.id, listOf(gammel, fremtidig, ny))
        opprettBehov(gjeldende, Definisjon.AVKLAR_BISTANDSBEHOV)

        val periode = service.utled(gjeldende).single().vurderinger.single()
        assertThat(periode.innhold.tekst()).isEqualTo("Ny")
        assertThat(periode.tidligereVurderinger.map { it.innhold.tekst() }).containsExactly("Ikke vedtatt")
    }

    @Test
    fun `historikk inneholder vedtatt snapshot og ikke tidligere lagringer i samme behandling`() {
        val forrige = nyBehandling()
        InMemoryBehandlingRepository.oppdaterBehandlingStatus(forrige.id, Status.AVSLUTTET)
        val behandling = nyBehandling(forrige)
        val vedtatt = bistand(forrige).copy(begrunnelse = "Vedtatt")
        InMemoryBistandRepository.lagre(forrige.id, listOf(vedtatt))
        InMemoryBistandRepository.lagre(
            behandling.id,
            listOf(bistand(behandling).copy(begrunnelse = "Første utkast", opprettet = tidspunkt.plusSeconds(10)))
        )
        InMemoryBistandRepository.lagre(
            behandling.id,
            listOf(bistand(behandling).copy(begrunnelse = "Siste utkast", opprettet = tidspunkt.plusSeconds(20)))
        )
        opprettBehov(behandling, Definisjon.AVKLAR_BISTANDSBEHOV)

        assertThat(service.utled(behandling).single().vurderinger.single().tidligereVurderinger.map { it.innhold.tekst() })
            .containsExactly("Vedtatt")
    }

    @Test
    fun `individuell begrunnelse har null periode og status med historikk bare fra vedtatt kjede`() {
        val forrige = nyBehandling()
        InMemoryBehandlingRepository.oppdaterBehandlingStatus(forrige.id, Status.AVSLUTTET)
        val behandling = nyBehandling(forrige)
        val senere = nyBehandling(behandling)
        val annenGren = nyBehandling(forrige)
        InMemoryBehandlingRepository.oppdaterBehandlingStatus(annenGren.id, Status.AVSLUTTET)
        listOf(forrige to "Vedtatt", behandling to "Ny", senere to "Senere", annenGren to "Annen gren")
            .forEach { (b, tekst) ->
                InMemorySykdomsvurderingForBrevRepository.lagre(
                    b.id, SykdomsvurderingForBrev(b.id, tekst, saksbehandler, LocalDateTime.of(2026, 1, 2, 12, 0))
                )
            }
        opprettBehov(behandling, Definisjon.SKRIV_SYKDOMSVURDERING_BREV)

        val periode = service.utled(behandling).single().vurderinger.single()
        assertThat(periode.fom).isNull()
        assertThat(periode.tom).isNull()
        assertThat(periode.status).isNull()
        assertThat(periode.vurdertIDenneBehandlingen).isTrue()
        assertThat(periode.innhold.tekst()).isEqualTo("Ny")
        assertThat(periode.tidligereVurderinger.map { it.innhold.tekst() }).containsExactly("Vedtatt")
    }

    @Test
    fun `avklaringsbehovet viser hvem som kvalitetssikret og besluttet, og om vurderingen ble sendt tilbake`() {
        val behandling = nyBehandling()
        opprettBehov(behandling, Definisjon.AVKLAR_BISTANDSBEHOV)
        InMemoryBistandRepository.lagre(behandling.id, listOf(bistand(behandling)))
        val behovene = InMemoryAvklaringsbehovRepository.hentAvklaringsbehovene(behandling.id)
        assertThat(service.utled(behandling).single().kvalitetssikretAv).isNull()

        behovene.vurderKvalitet(Definisjon.AVKLAR_BISTANDSBEHOV, true, "ok", Bruker("Z222222"))
        behovene.vurderTotrinn(Definisjon.AVKLAR_BISTANDSBEHOV, false, "tilbake", Bruker("Z333333"))

        val oppsummering = service.utled(behandling).single()
        assertThat(oppsummering.kvalitetssikretAv?.bruker).isEqualTo(Bruker("Z222222"))
        assertThat(oppsummering.kvalitetssikretAv?.erRetur).isFalse()
        assertThat(oppsummering.besluttetAv?.bruker).isEqualTo(Bruker("Z333333"))
        assertThat(oppsummering.besluttetAv?.erRetur).isTrue()
    }

    @Test
    fun `lovvalg og overstyring gir egne avklaringsbehov med faglig utfall og begge begrunnelser`() {
        val behandling = nyBehandling()
        opprettBehov(behandling, Definisjon.AVKLAR_LOVVALG_MEDLEMSKAP)
        opprettBehov(behandling, Definisjon.MANUELL_OVERSTYRING_LOVVALG)
        val lovvalg = ManuellVurderingForLovvalgMedlemskap(
            lovvalg = LovvalgDto("Norsk lovvalg", EØSLandEllerLandMedAvtale.NOR),
            medlemskap = MedlemskapDto("Medlem", true),
            vurdertAv = saksbehandler,
            vurdertDato = LocalDateTime.of(2026, 1, 2, 12, 0),
            fom = 1 januar 2026,
            vurdertIBehandling = behandling.id
        )
        InMemoryLovvalgMedlemskapRepository.lagreVurderinger(
            behandling.id,
            listOf(
                lovvalg,
                lovvalg.copy(
                    lovvalg = LovvalgDto("Svensk lovvalg", EØSLandEllerLandMedAvtale.SWE),
                    medlemskap = null,
                    overstyrt = true
                )
            )
        )

        val oppsummering = service.utled(behandling)
        assertThat(oppsummering.map { it.avklaringsbehovKode }).containsExactly(
            Definisjon.AVKLAR_LOVVALG_MEDLEMSKAP.kode, Definisjon.MANUELL_OVERSTYRING_LOVVALG.kode
        )
        assertThat(oppsummering.first().vurderinger.single().status).isEqualTo(VurderingStatus.OPPFYLT)
        assertThat(oppsummering.first().vurderinger.single().innhold).isEqualTo(
            LovvalgMedlemskapInnhold("Norsk lovvalg", EØSLandEllerLandMedAvtale.NOR, "Medlem", true)
        )
        assertThat(oppsummering.last().vurderinger.single().innhold).isEqualTo(
            LovvalgMedlemskapInnhold("Svensk lovvalg", EØSLandEllerLandMedAvtale.SWE, null, null)
        )
        assertThat(oppsummering.last().vurderinger.single().status).isEqualTo(VurderingStatus.IKKE_OPPFYLT)
    }

    @Test
    fun `sykdom skiller ordinært oppfylt betinget yrkesskade og ikke oppfylt`() {
        val behandling = nyBehandling()
        val ordinær = sykdom(behandling)
        val forventninger = listOf(
            ordinær to VurderingStatus.OPPFYLT,
            ordinær.copy(
                erNedsettelseIArbeidsevneMerEnnHalvparten = false,
                erNedsettelseIArbeidsevneMerEnnYrkesskadeGrense = true
            ) to VurderingStatus.OPPFYLT_VED_ARSAKSSAMMENHENG,
            ordinær.copy(harSkadeSykdomEllerLyte = false) to VurderingStatus.IKKE_OPPFYLT,
            ordinær.copy(harNedsattArbeidsevne = ArbeidsevneNedsattValg.JA_FORBIGÅENDE_PROBLEMER) to
                    VurderingStatus.IKKE_OPPFYLT,
            ordinær.copy(harNedsattArbeidsevne = ArbeidsevneNedsattValg.NEI_MEN_STUDENT) to null
        )
        forventninger.forEach { (vurdering, status) ->
            InMemorySykdomRepository.lagre(behandling.id, listOf(vurdering))
            val resultat = Vilkårsvurderinger(inMemoryRepositoryProvider, Definisjon.AVKLAR_SYKDOM, visVedtakslengdeBeslutninger = false).hent(behandling)
            assertThat(resultat.single().status).isEqualTo(status)
        }
    }

    @Test
    fun `automatiske vurderinger gir ikke avklaringsbehov selv om behovet er løst`() {
        val behandling = nyBehandling()
        opprettBehov(behandling, Definisjon.AVKLAR_BISTANDSBEHOV)
        InMemoryBistandRepository.lagre(behandling.id, listOf(bistand(behandling).copy(vurdertAv = SYSTEMBRUKER)))

        assertThat(service.utled(behandling)).isEmpty()
    }

    @Test
    fun `historikken følger opphavsbehandling selv når tidspunkt er like og perioder er delvis erstattet`() {
        val gammel = Oppsummeringsvurdering(
            Periode(1 januar 2026, 30 juni 2026), VurderingStatus.IKKE_OPPFYLT, "Gammel",
            saksbehandler, tidspunkt
        )
        val første = BehandlingId(1)
        val nyeste = BehandlingId(2)
        val ny = gammel.copy(
            periode = Periode(1 januar 2026, 31 januar 2026),
            status = VurderingStatus.OPPFYLT,
            begrunnelse = "Ny"
        )

        val perioder = byggPeriodevurderinger(
            nyeste, listOf(gammel, ny), første, listOf(gammel)
        )
        assertThat(perioder).hasSize(2)
        assertThat(perioder.first().vurdertIDenneBehandlingen).isTrue()
        assertThat(perioder.first().tidligereVurderinger.single().tom).isEqualTo(30 juni 2026)
        assertThat(perioder.last().vurdertIDenneBehandlingen).isFalse()
        assertThat(perioder.last().tidligereVurderinger).isEmpty()
    }

    @Test
    fun `alle ytelser vises sammen i ett avklaringsbehov og manuell bekreftelse er nok`() {
        val behandling = nyBehandling()
        opprettBehov(behandling, Definisjon.AVKLAR_SAMORDNING_GRADERING)
        val periode = Periode(1 januar 2026, 30 juni 2026)
        InMemorySamordningVurderingRepository.lagreVurderinger(
            behandling.id,
            SamordningVurderingGrunnlag(
                begrunnelse = "Samordning",
                vurderinger = setOf(
                    SamordningVurdering(
                        Ytelse.SYKEPENGER, setOf(SamordningVurderingPeriode(periode, Prosent(50), manuell = false))
                    ),
                    SamordningVurdering(
                        Ytelse.FORELDREPENGER, setOf(SamordningVurderingPeriode(periode, Prosent(0), manuell = null))
                    )
                ),
                vurdertAv = saksbehandler,
                vurdertTidspunkt = LocalDateTime.of(2026, 1, 2, 12, 0)
            )
        )

        val vurdering = service.utled(behandling).single().vurderinger.single()
        assertThat(vurdering.status).isNull()
        val innhold = vurdering.innhold as SamordningGraderingInnhold
        assertThat(innhold.ytelser.map { it.ytelseType to it.gradering })
            .containsExactlyInAnyOrder(Ytelse.SYKEPENGER to 50, Ytelse.FORELDREPENGER to 0)
    }

    @Test
    fun `vedtakslengde foretrekker manuell vurdering fremfor nyere automatikk i samme behandling`() {
        val behandling = nyBehandling()
        opprettBehov(behandling, Definisjon.AVKLAR_VEDTAKSLENGDE)
        val manuell = VedtakslengdeVurdering(
            sluttdato = 30 juni 2026,
            utvidetMed = ÅrMedHverdager.FØRSTE_ÅR,
            årsaker = listOf(VedtakslengdeÅrsak.MAKS_ETT_ÅR),
            vurdertAv = saksbehandler,
            vurdertIBehandling = behandling.id,
            opprettet = tidspunkt,
            begrunnelse = "Manuell vedtakslengde"
        )
        InMemoryVedtakslengdeRepository.lagre(
            behandling.id,
            listOf(
                manuell,
                manuell.copy(vurdertAv = SYSTEMBRUKER, opprettet = tidspunkt.plusSeconds(60), sluttdato = 1 juli 2026)
            )
        )

        val periode = service.utled(behandling).single().vurderinger.single()
        assertThat(periode.status).isEqualTo(VurderingStatus.VEDTAKSPERIODE_MANUELL)
        assertThat(periode.innhold.tekst()).isEqualTo("Vedtak til og med 30.06.2026.\n\nManuell vedtakslengde")
        assertThat(periode.fom).isEqualTo(1 januar 2026)
        assertThat(periode.tom).isEqualTo(30 juni 2026)
    }

    @Test
    fun `vedtakslengde viser alle vurderinger som beholder sluttdatoen når toggelen er på`() {
        val første = nyBehandling()
        val andre = nyBehandling(første)
        val tredje = nyBehandling(andre)
        val fjerde = nyBehandling(tredje)
        val automatisk = VedtakslengdeVurdering(
            sluttdato = 31 desember 2026,
            utvidetMed = ÅrMedHverdager.FØRSTE_ÅR,
            årsaker = listOf(VedtakslengdeÅrsak.AUTOMATISK),
            vurdertAv = SYSTEMBRUKER,
            vurdertIBehandling = første.id,
            opprettet = tidspunkt,
            begrunnelse = "Automatisk"
        )
        val beholdt = automatisk.copy(
            vurdertAv = saksbehandler, vurdertIBehandling = andre.id, opprettet = tidspunkt.plusSeconds(60)
        )
        val beholdtIgjen = beholdt.copy(vurdertIBehandling = tredje.id, opprettet = tidspunkt.plusSeconds(120))
        val forlenget = beholdt.copy(
            sluttdato = 30 juni 2027, vurdertIBehandling = fjerde.id, opprettet = tidspunkt.plusSeconds(180)
        )
        InMemoryVedtakslengdeRepository.lagre(andre.id, listOf(automatisk, beholdt))
        InMemoryVedtakslengdeRepository.lagre(fjerde.id, listOf(automatisk, beholdt, beholdtIgjen, forlenget))
        opprettBehov(andre, Definisjon.AVKLAR_VEDTAKSLENGDE)
        opprettBehov(fjerde, Definisjon.AVKLAR_VEDTAKSLENGDE)

        // Med toggelen av skal en beholdt sluttdato fortsatt kunne vises hos beslutter
        val medToggleAv = service.utled(andre).single().vurderinger.single()
        assertThat((medToggleAv.innhold as VedtakslengdeInnhold).endring).isNull()

        val iAndre = serviceMedVedtakslengdeBeslutninger.utled(andre).single().vurderinger.single()
        assertThat(iAndre.fom).isNull()
        assertThat(iAndre.vurdertIDenneBehandlingen).isTrue()
        assertThat((iAndre.innhold as VedtakslengdeInnhold).endring).isEqualTo(Vedtakslengdeendringstype.BEHOLDT)

        val iFjerde = serviceMedVedtakslengdeBeslutninger.utled(fjerde).single().vurderinger
        assertThat(iFjerde.map { it.innhold as VedtakslengdeInnhold }.map { it.endring to it.forrigeSluttdato })
            .containsExactly(
                Vedtakslengdeendringstype.BEHOLDT to (31 desember 2026),
                Vedtakslengdeendringstype.BEHOLDT to (31 desember 2026),
                Vedtakslengdeendringstype.FORLENGET to (31 desember 2026)
            )
        assertThat(iFjerde.last().fom).isEqualTo(1 januar 2027)
    }

    @Test
    fun `vedtakslengde er som før når toggelen er av, og like perioder med toggelen på`() {
        val første = nyBehandling()
        val andre = nyBehandling(første)
        val manuell = VedtakslengdeVurdering(
            sluttdato = 31 desember 2026,
            utvidetMed = ÅrMedHverdager.FØRSTE_ÅR,
            årsaker = listOf(VedtakslengdeÅrsak.MAKS_ETT_ÅR),
            vurdertAv = saksbehandler,
            vurdertIBehandling = første.id,
            opprettet = tidspunkt,
            begrunnelse = "Første"
        )
        val forlenget = manuell.copy(
            sluttdato = 30 juni 2027, vurdertIBehandling = andre.id, opprettet = tidspunkt.plusSeconds(60)
        )
        InMemoryVedtakslengdeRepository.lagre(første.id, listOf(manuell))
        InMemoryVedtakslengdeRepository.lagre(andre.id, listOf(manuell, forlenget))
        opprettBehov(andre, Definisjon.AVKLAR_VEDTAKSLENGDE)

        val av = service.utled(andre).single().vurderinger
        val på = serviceMedVedtakslengdeBeslutninger.utled(andre).single().vurderinger

        assertThat(av.map { it.innhold as VedtakslengdeInnhold })
            .allMatch { it.endring == null && it.forrigeSluttdato == null }
        assertThat(av.map { it.fom to it.tom }).containsExactly(
            (1 januar 2026) to (31 desember 2026), (1 januar 2027) to (30 juni 2027)
        )
        val påUtenNyeFelter = på.map {
            it.copy(innhold = (it.innhold as VedtakslengdeInnhold).copy(endring = null, forrigeSluttdato = null))
        }
        assertThat(påUtenNyeFelter).isEqualTo(av)
    }

    @Test
    fun `vedtakslengde viser ikke automatisk vedtaksperiode`() {
        val behandling = nyBehandling()
        opprettBehov(behandling, Definisjon.AVKLAR_VEDTAKSLENGDE)
        val automatisk = VedtakslengdeVurdering(
            sluttdato = 31 desember 2026,
            utvidetMed = ÅrMedHverdager.FØRSTE_ÅR,
            årsaker = listOf(VedtakslengdeÅrsak.AUTOMATISK),
            vurdertAv = SYSTEMBRUKER,
            vurdertIBehandling = behandling.id,
            opprettet = tidspunkt,
            begrunnelse = "Automatisk"
        )
        InMemoryVedtakslengdeRepository.lagre(behandling.id, listOf(automatisk))

        assertThat(service.utled(behandling).flatMap { it.vurderinger }).isEmpty()
    }

    @Test
    fun `helseinstitusjon viser institusjonene i oppholdet vurderingen gjelder for`() {
        val behandling = nyBehandling()
        opprettBehov(behandling, Definisjon.AVKLAR_HELSEINSTITUSJON)
        val repo = inMemoryRepositoryProvider.provide<InstitusjonsoppholdRepository>()
        repo.lagreOpphold(
            behandling.id,
            listOf(
                Institusjonsopphold(Institusjonstype.HS, Oppholdstype.H, 1 januar 2026, 31 januar 2026, "1", "sykehus a"),
                Institusjonsopphold(Institusjonstype.HS, Oppholdstype.H, 1 februar 2026, 28 februar 2026, "2", "sykehus b"),
            )
        )
        repo.lagreHelseVurdering(
            behandling.id,
            listOf(
                HelseinstitusjonVurdering(
                    begrunnelse = "Institusjon",
                    faarFriKostOgLosji = true,
                    forsoergerEktefelle = false,
                    harFasteUtgifter = false,
                    periode = Periode(1 januar 2026, 28 februar 2026),
                    vurdertIBehandling = behandling.id,
                    vurdertAv = saksbehandler,
                    vurdertTidspunkt = LocalDateTime.of(2026, 1, 2, 12, 0)
                )
            )
        )

        val innhold = service.utled(behandling).single().vurderinger.single().innhold as HelseinstitusjonInnhold
        assertThat(innhold.opphold?.oppholdFra).isEqualTo(1 januar 2026)
        assertThat(innhold.opphold?.avsluttetDato).isEqualTo(28 februar 2026)
        assertThat(innhold.opphold?.delperioder?.map { it.institusjonsnavn })
            .containsExactly("sykehus a", "sykehus b")
    }

    @Test
    fun `institusjon skiller reduksjon ingen reduksjon og historisk vurdering uten beregning`() {
        val behandling = nyBehandling()
        opprettBehov(behandling, Definisjon.AVKLAR_HELSEINSTITUSJON)
        val første = HelseinstitusjonVurdering(
            begrunnelse = "Institusjon",
            faarFriKostOgLosji = true,
            forsoergerEktefelle = false,
            harFasteUtgifter = false,
            periode = Periode(1 januar 2026, 31 januar 2026),
            vurdertIBehandling = behandling.id,
            vurdertAv = saksbehandler,
            vurdertTidspunkt = LocalDateTime.of(2026, 1, 2, 12, 0)
        )
        inMemoryRepositoryProvider.provide<InstitusjonsoppholdRepository>().lagreHelseVurdering(
            behandling.id,
            listOf(
                første,
                første.copy(periode = Periode(1 juni 2026, 30 juni 2026), harFasteUtgifter = true),
                første.copy(
                    periode = Periode(1 juli 2026, 31 juli 2026),
                    erHistoriskUtenReduksjonsberegning = true,
                    vurdertAv = null
                )
            )
        )

        val perioder = service.utled(behandling).single().vurderinger
        assertThat(perioder.map { it.status }).containsExactly(
            VurderingStatus.REDUKSJON,
            VurderingStatus.IKKE_REDUKSJON,
            VurderingStatus.HISTORISK_UTEN_REDUKSJONSBEREGNING
        )
        assertThat(perioder.last().vurdertAv).isNull()
    }

    @Test
    fun `automatikk uten dato utelates uten å gjenopplive en erstattet manuell vurdering`() {
        val forrige = BehandlingId(1)
        val gjeldende = BehandlingId(2)
        val gammel = Oppsummeringsvurdering(
            null, VurderingStatus.OPPFYLT, "Manuell", saksbehandler, tidspunkt, forrige
        )
        val automatisk = gammel.copy(
            bruker = SYSTEMBRUKER, opprettet = null, vurdertIBehandling = gjeldende, begrunnelse = "Automatisk"
        )
        assertThat(
            byggPeriodevurderinger(
                gjeldende, listOf(gammel, automatisk), forrige, listOf(gammel)
            )
        ).isEmpty()
    }

    @Test
    fun `refusjonskrav beholder manuell ansvarlig etter automatisk avslutning`() {
        val behandling = nyBehandling()
        opprettBehov(behandling, Definisjon.SAMORDNING_REFUSJONS_KRAV)
        inMemoryRepositoryProvider.provide<TjenestepensjonRefusjonsKravVurderingRepository>().lagre(
            behandling.sakId,
            behandling.id,
            TjenestepensjonRefusjonskravVurdering(
                harKrav = false,
                fom = null,
                tom = null,
                begrunnelse = "Ingen refusjonskrav"
            )
        )
        InMemoryAvklaringsbehovRepository.hentAvklaringsbehovene(behandling.id)
            .løsAvklaringsbehov(Definisjon.SAMORDNING_REFUSJONS_KRAV, "", SYSTEMBRUKER)

        val periode = service.utled(behandling).single().vurderinger.single()

        assertThat(periode.innhold.tekst()).isEqualTo("Ingen refusjonskrav")
        assertThat(periode.vurdertAv?.bruker).isEqualTo(saksbehandler)
    }

    @Test
    fun `tidligere vedtatt snapshot utelater erstattede utkast og avgrenser delvis erstattede perioder`() {
        val forrige = BehandlingId(1)
        val gjeldende = BehandlingId(2)
        val utkast = Oppsummeringsvurdering(
            Periode(1 januar 2026, 30 juni 2026), VurderingStatus.IKKE_OPPFYLT,
            "Første utkast", saksbehandler, tidspunkt, forrige
        )
        val vedtatt = utkast.copy(
            periode = Periode(1 januar 2026, 31 januar 2026),
            begrunnelse = "Vedtatt", opprettet = tidspunkt.plusSeconds(60)
        )
        val ny = utkast.copy(
            periode = vedtatt.periode, begrunnelse = "Ny", vurdertIBehandling = gjeldende
        )
        val perioder = byggPeriodevurderinger(
            gjeldende, listOf(ny), forrige, listOf(utkast, vedtatt)
        )

        assertThat(perioder.single().tidligereVurderinger.map { it.innhold.tekst() }).containsExactly("Vedtatt")

        val senerePeriode = byggPeriodevurderinger(
            gjeldende, listOf(ny.copy(periode = Periode(1 juni 2026, 30 juni 2026))),
            forrige, listOf(utkast, vedtatt)
        ).single().tidligereVurderinger.single()
        assertThat(senerePeriode.innhold.tekst()).isEqualTo("Første utkast")
        assertThat(senerePeriode.fom).isEqualTo((31 januar 2026).plusDays(1))
    }

    @Test
    fun `tidligere vurderinger er det som gjaldt i forrige behandling også når det er videreført fra eldre`() {
        val første = BehandlingId(1)
        val forrige = BehandlingId(2)
        val gjeldende = BehandlingId(3)
        val gammel = Oppsummeringsvurdering(
            Periode(1 januar 2026, 30 juni 2026), VurderingStatus.OPPFYLT,
            "Første vedtak", saksbehandler, tidspunkt, første
        )
        val nyere = gammel.copy(
            periode = Periode(1 januar 2026, 31 januar 2026), begrunnelse = "Andre vedtak", vurdertIBehandling = forrige
        )
        val ny = gammel.copy(begrunnelse = "Ny", vurdertIBehandling = gjeldende)
        val historikk = byggPeriodevurderinger(
            gjeldende, listOf(ny), forrige, listOf(gammel, nyere)
        ).single().tidligereVurderinger

        assertThat(historikk.map { it.innhold.tekst() }).containsExactly("Andre vedtak", "Første vedtak")
    }

    @Test
    fun `videreført vurdering forblir videreført selv om registerberiket innhold er endret`() {
        val forrige = BehandlingId(1)
        val gjeldende = BehandlingId(2)
        val iForrige = Oppsummeringsvurdering(
            null, null, "Yrkesskade", saksbehandler, tidspunkt, innhold = TekstInnhold("Gammelt register")
        )
        val iGjeldende = iForrige.copy(innhold = TekstInnhold("Nytt register"))

        val periode = byggPeriodevurderinger(gjeldende, listOf(iGjeldende), forrige, listOf(iForrige)).single()

        assertThat(periode.vurdertIDenneBehandlingen).isFalse()
        assertThat(periode.tidligereVurderinger).isEmpty()
        assertThat(periode.innhold.tekst()).isEqualTo("Nytt register")
    }

    @Test
    fun `videreført vurdering fra forgjenger med høyere ID enn opphavet beholdes`() {
        val b3 = BehandlingId(3)
        val b4 = BehandlingId(4)
        val b2 = BehandlingId(2)
        val fraB3 = Oppsummeringsvurdering(
            Periode(1 januar 2026, 30 juni 2026), VurderingStatus.OPPFYLT,
            "Fra tredje", saksbehandler, tidspunkt, b3
        )
        val perioder = byggPeriodevurderinger(b2, listOf(fraB3), b4, listOf(fraB3))
        assertThat(perioder.single().vurdertIDenneBehandlingen).isFalse()
        assertThat(perioder.single().innhold.tekst()).isEqualTo("Fra tredje")
    }

    @Test
    fun `uendret barnetillegg er ikke ny selv om signaturen fornyes for hele grunnlaget`() {
        val forrige = BehandlingId(1)
        val gjeldende = BehandlingId(2)
        val nyttTidspunkt = tidspunkt.plusSeconds(3 * 86400)
        fun barn(ident: String, begrunnelse: String, opprettet: Instant, navn: String?) = Oppsummeringsvurdering(
            Periode(1 januar 2026, 30 juni 2026), VurderingStatus.OPPFYLT, begrunnelse, saksbehandler, opprettet,
            gruppe = ident, felleSignatur = true,
            innhold = BarnetilleggInnhold(begrunnelse, true, null, ident, navn, null, false)
        )

        val perioder = byggPeriodevurderinger(
            gjeldende,
            listOf(barn("1", "Endret", nyttTidspunkt, "Kari"), barn("2", "Uendret", nyttTidspunkt, "Ola")),
            forrige,
            listOf(barn("1", "Opprinnelig", tidspunkt, null), barn("2", "Uendret", tidspunkt, null))
        )

        assertThat(perioder.map { it.vurdertIDenneBehandlingen }).containsExactly(true, false)
        val uendret = perioder.single { !it.vurdertIDenneBehandlingen }
        assertThat(uendret.tidligereVurderinger).isEmpty()
        assertThat(uendret.vurdertAv?.dato).isEqualTo(java.time.LocalDate.of(2026, 1, 2))
    }

    @Test
    fun `uendret soning er ikke ny selv om signaturen fornyes for hele grunnlaget`() {
        val forrige = nyBehandling()
        val repo = inMemoryRepositoryProvider.provide<InstitusjonsoppholdRepository>()
        repo.lagreSoningsVurdering(
            forrige.id, saksbehandler,
            listOf(
                Soningsvurdering(true, "Stans", 1 januar 2026),
                Soningsvurdering(false, "Opprinnelig", 1 mars 2026)
            )
        )
        InMemoryBehandlingRepository.oppdaterBehandlingStatus(forrige.id, Status.AVSLUTTET)
        val behandling = nyBehandling(forrige)
        Thread.sleep(5)
        repo.lagreSoningsVurdering(
            behandling.id, saksbehandler,
            listOf(
                Soningsvurdering(true, "Stans", 1 januar 2026),
                Soningsvurdering(false, "Endret", 1 mars 2026)
            )
        )
        opprettBehov(behandling, Definisjon.AVKLAR_SONINGSFORRHOLD)

        val perioder = service.utled(behandling).single().vurderinger
        assertThat(perioder.map { it.vurdertIDenneBehandlingen }).containsExactly(false, true)
        assertThat(perioder.first().tidligereVurderinger).isEmpty()
    }

    @Test
    fun `uendret soning med forkortet periode er videreført uten opphavsbehandling`() {
        val forrige = BehandlingId(1)
        val gjeldende = BehandlingId(2)
        val nyttTidspunkt = tidspunkt.plusSeconds(86400)
        fun soning(periode: Periode, begrunnelse: String, opprettet: Instant) = Oppsummeringsvurdering(
            periode, VurderingStatus.OPPFYLT, begrunnelse, saksbehandler, opprettet,
            gruppe = Unit, felleSignatur = true
        )

        val perioder = byggPeriodevurderinger(
            gjeldende,
            listOf(
                soning(Periode(1 januar 2026, 28 februar 2026), "Stans", nyttTidspunkt),
                soning(Periode(1 mars 2026, Tid.MAKS), "Opphold", nyttTidspunkt)
            ),
            forrige,
            listOf(soning(Periode(1 januar 2026, Tid.MAKS), "Stans", tidspunkt))
        )

        assertThat(perioder.map { it.vurdertIDenneBehandlingen }).containsExactly(false, true)
        assertThat(perioder.first().vurdertAv?.dato).isEqualTo(java.time.LocalDate.of(2026, 1, 2))
    }

    @Test
    fun `uendret åpen vurdering forkortet av nye perioder er videreført og står igjen som tidligere vurdering på de nye`() {
        val forrige = BehandlingId(1)
        val gjeldende = BehandlingId(2)
        val gammel = Oppsummeringsvurdering(
            Periode(4 november 2026, Tid.MAKS), VurderingStatus.OPPFYLT, "Oppfylt", saksbehandler, tidspunkt,
            vurdertIBehandling = forrige
        )
        val nyIkkeOppfylt = Oppsummeringsvurdering(
            Periode(15 desember 2026, Tid.MAKS), VurderingStatus.IKKE_OPPFYLT, "Ikke oppfylt", saksbehandler,
            tidspunkt.plusSeconds(86400), vurdertIBehandling = gjeldende
        )
        val nyOppfylt = Oppsummeringsvurdering(
            Periode(22 desember 2026, Tid.MAKS), VurderingStatus.OPPFYLT, "Oppfylt igjen", saksbehandler,
            tidspunkt.plusSeconds(2 * 86400), vurdertIBehandling = gjeldende
        )

        val perioder = byggPeriodevurderinger(gjeldende, listOf(gammel, nyIkkeOppfylt, nyOppfylt), forrige, listOf(gammel))

        assertThat(perioder.map { it.vurdertIDenneBehandlingen }).containsExactly(false, true, true)
        assertThat(perioder.first().tom).isEqualTo(14 desember 2026)
        assertThat(perioder.first().tidligereVurderinger).isEmpty()
        assertThat(perioder.drop(1).map { it.tidligereVurderinger.map { v -> v.fom } })
            .containsExactly(listOf(4 november 2026), listOf(4 november 2026))
    }

    private fun nyBehandling(forrige: Behandling? = null): Behandling = InMemoryBehandlingRepository.opprettBehandling(
        sakId = forrige?.let { InMemorySakRepository.hent(it.sakId).id }
            ?: opprettInMemorySak(1 januar 2026).id,
        typeBehandling = if (forrige == null) TypeBehandling.Førstegangsbehandling else TypeBehandling.Revurdering,
        vurderingsbehovOgÅrsak = VurderingsbehovOgÅrsak(emptyList(), ÅrsakTilOpprettelse.SØKNAD),
        forrigeBehandlingId = forrige?.id
    )

    private fun opprettBehov(behandling: Behandling, definisjon: Definisjon, løs: Boolean = true) {
        val behovene = InMemoryAvklaringsbehovRepository.hentAvklaringsbehovene(behandling.id)
        behovene.opprett(definisjon, definisjon.løsesISteg, null, null, null, gradBehov = null)
        if (løs) behovene.løsAvklaringsbehov(definisjon, "", saksbehandler)
    }

    private fun bistand(behandling: Behandling) = Bistandsvurdering(
        begrunnelse = "Bistand",
        erBehovForAktivBehandling = true,
        erBehovForArbeidsrettetTiltak = false,
        erBehovForAnnenOppfølging = false,
        overgangBegrunnelse = null,
        skalVurdereAapIOvergangTilArbeid = null,
        vurdertAv = saksbehandler,
        fom = 1 januar 2026,
        tom = null,
        opprettet = tidspunkt,
        vurdertIBehandling = behandling.id
    )

    private fun sykdom(behandling: Behandling) = Sykdomsvurdering(
        begrunnelse = "Sykdom",
        vurderingenGjelderFra = 1 januar 2026,
        vurderingenGjelderTil = null,
        harSkadeSykdomEllerLyte = true,
        erSkadeSykdomEllerLyteVesentligdel = true,
        erNedsettelseIArbeidsevneMerEnnHalvparten = true,
        erNedsettelseIArbeidsevneMerEnnYrkesskadeGrense = null,
        yrkesskadeBegrunnelse = null,
        harNedsattArbeidsevne = ArbeidsevneNedsattValg.JA,
        diagnose = null,
        vurdertAv = saksbehandler,
        vurdertIBehandling = behandling.id,
        opprettet = tidspunkt
    )
}

object VedtakslengdeBeslutningerPåskrudd :
    FakeUnleashBaseWithDefaultDisabled(listOf(BehandlingsflytFeature.VedtakslengdeBeslutninger))

private fun VurderingInnhold.tekst(): String = when (this) {
    is TekstInnhold -> begrunnelse
    is BistandInnhold -> begrunnelse
    is SykdomInnhold -> begrunnelse
    is LovvalgMedlemskapInnhold -> lovvalgBegrunnelse
    is ForutgåendeMedlemskapInnhold -> begrunnelse
    is OppholdskravInnhold -> begrunnelse
    is SykepengeerstatningInnhold -> begrunnelse
    is StudentInnhold -> begrunnelse
    is OvergangArbeidInnhold -> begrunnelse
    is OvergangUføreInnhold -> begrunnelse
    is YrkesskadeInnhold -> begrunnelse
    is FritakMeldepliktInnhold -> begrunnelse
    is MeldepliktOverstyringInnhold -> begrunnelse
    is ArbeidsevneInnhold -> begrunnelse
    is BeregningstidspunktInnhold -> slåSammen(begrunnelse, ytterligereNedsattBegrunnelse)
    is YrkesskadeinntektInnhold -> begrunnelse
    is ManuellInntektInnhold -> begrunnelse
    is InntektsbortfallInnhold -> begrunnelse
    is BarnetilleggInnhold -> begrunnelse
    is SoningInnhold -> begrunnelse
    is Avslag11_27Innhold -> begrunnelse
    is SamordningGraderingInnhold -> begrunnelse
    is AndreStatligeYtelserInnhold -> begrunnelse
    is SykestipendInnhold -> begrunnelse
    is RefusjonskravInnhold -> begrunnelse
    is BarnepensjonInnhold -> begrunnelse
    is SamordningUføreInnhold -> begrunnelse
    is SamordningArbeidsgiverInnhold -> begrunnelse
    is HelseinstitusjonInnhold -> begrunnelse
    is ArbeidsopptrappingInnhold -> begrunnelse
    is EtableringEgenVirksomhetInnhold -> begrunnelse
    is FormkravInnhold -> begrunnelse
    is KlagevurderingKontorInnhold -> begrunnelse
    is KlagevurderingNayInnhold -> begrunnelse
    is Aktivitetsplikt11_7Innhold -> begrunnelse
    is Aktivitetsplikt11_9Innhold -> begrunnelse
    is VedtakslengdeInnhold ->
        "Vedtak til og med ${sluttdato.format(DateTimeFormatter.ofPattern("dd.MM.uuuu"))}.\n\n$begrunnelse"
}
