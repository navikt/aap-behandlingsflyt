package no.nav.aap.overgangarbeid

import no.nav.aap.behandlingsflyt.behandling.vilkår.TidligereVurderinger
import no.nav.aap.behandlingsflyt.behandling.vilkår.overganguføre.OvergangUføreFaktagrunnlag
import no.nav.aap.behandlingsflyt.behandling.vilkår.overganguføre.OvergangUføreVilkår
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Avslagsårsak
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.RettighetsType
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Utfall
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Vilkårsvurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.overgangufore.OvergangUføreGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.overgangufore.OvergangUføreVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.overgangufore.UføreSøknadVedtakResultat
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.ArbeidsevneNedsattValg
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.Sykdomsvurdering
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.bistandsbehov.Bistandsvurdering
import no.nav.aap.komponenter.tidslinje.Tidslinje
import no.nav.aap.komponenter.tidslinje.tidslinjeOf
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Bruker
import no.nav.aap.komponenter.verdityper.Prosent
import no.nav.aap.komponenter.verdityper.Tid
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.ZoneOffset

class OvergangArbeidValideringTest {
    private val data = OvergangArbeidTestdata()

    @Test
    fun `Innsending av nei på 11-17 er tillatt uten forutgående AAP eller oppfylte krav til overgang arbeid`() {
        val konsistens = OvergangArbeidValidering.nårVurderingErKonsistent(
            overgangArbeidTidslinje = Tidslinje(
                data.rettighetsperiode,
                data.vurdering(brukerRettPåAAP = false, fom = data.rettighetsperiode.fom)
            ),
            sykdomstidslinje = Tidslinje(data.rettighetsperiode, data.sykdomsvurdering(true)),
            bistandtidslinje = Tidslinje(data.rettighetsperiode, data.bistandsvurdering(true)),
            overgangUføreVilkårTidslinje = Tidslinje(data.rettighetsperiode, data.overgangUføreVilkår(true)),
            uføregradTidslinje = Tidslinje(data.rettighetsperiode, Prosent(0)),
            behandlingsutfall = Tidslinje(data.rettighetsperiode, TidligereVurderinger.PotensieltOppfylt(null)),
            rettighetsperiode = data.rettighetsperiode
        )

        assertThat(konsistens.segment(data.rettighetsperiode.fom)?.verdi).isTrue()
        assertThat(ugyldigePerioder(konsistens)).isEmpty()
    }

    @Test
    fun `Skal ikke tillate 11-17-vurdering samtidig som 11-5 oppfylt når bruker ikke er ufør`() {
        val konsistens = OvergangArbeidValidering.nårVurderingErKonsistent(
            overgangArbeidTidslinje = Tidslinje(
                data.rettighetsperiode,
                data.vurdering(fom = data.rettighetsperiode.fom)
            ),
            sykdomstidslinje = data.sykdomstidslinje(),
            bistandtidslinje = Tidslinje(data.rettighetsperiode, data.bistandsvurdering(false)),
            overgangUføreVilkårTidslinje = Tidslinje(data.rettighetsperiode, data.overgangUføreVilkår(false)),
            uføregradTidslinje = Tidslinje.empty(),
            behandlingsutfall = data.utfall(),
            rettighetsperiode = data.rettighetsperiode
        )

        assertThat(ugyldigePerioder(konsistens)).containsExactly(data.ordinærPeriode)
    }

    @Test
    fun `Innvilget 11-17-vurdering krever minst én tidligere dag med ordinær AAP`() {
        val konsistens = OvergangArbeidValidering.nårVurderingErKonsistent(
            overgangArbeidTidslinje = Tidslinje(data.overgangArbeidPeriode, data.vurdering()),
            sykdomstidslinje = data.sykdomstidslinje(),
            bistandtidslinje = Tidslinje(data.rettighetsperiode, data.bistandsvurdering(false)),
            overgangUføreVilkårTidslinje = Tidslinje(data.rettighetsperiode, data.overgangUføreVilkår(false)),
            uføregradTidslinje = Tidslinje.empty(),
            behandlingsutfall = Tidslinje(data.rettighetsperiode, TidligereVurderinger.PotensieltOppfylt(null)),
            rettighetsperiode = data.rettighetsperiode
        )

        assertThat(ugyldigePerioder(konsistens)).containsExactly(data.overgangArbeidPeriode)
    }

    @Test
    fun `Kan ikke vurdere 11-17 til oppfylt uten minst én dag med forutgående AAP`() {
        val førsteDag = Periode(data.overgangArbeidFraDato.minusDays(1), data.overgangArbeidFraDato.minusDays(1))
        val konsistens = OvergangArbeidValidering.nårVurderingErKonsistent(
            overgangArbeidTidslinje = Tidslinje(
                Periode(førsteDag.fom, Tid.MAKS),
                data.vurdering(fom = førsteDag.fom)
            ),
            sykdomstidslinje = Tidslinje(data.rettighetsperiode, data.sykdomsvurdering(false)),
            bistandtidslinje = Tidslinje(data.rettighetsperiode, data.bistandsvurdering(false)),
            overgangUføreVilkårTidslinje = Tidslinje(data.rettighetsperiode, data.overgangUføreVilkår(false)),
            uføregradTidslinje = Tidslinje.empty(),
            behandlingsutfall = tidslinjeOf(
                førsteDag to TidligereVurderinger.PotensieltOppfylt(RettighetsType.BISTANDSBEHOV),
                data.overgangArbeidPeriode to TidligereVurderinger.PotensieltOppfylt(null)
            ),
            rettighetsperiode = data.rettighetsperiode
        )

        assertThat(ugyldigePerioder(konsistens)).containsExactly(førsteDag)
        assertThat(konsistens.segment(data.overgangArbeidFraDato)?.verdi).isTrue()
    }

    @Test
    fun `Innvilget 11-17-vurdering er er tillatt ved oppfylt sykdom og delvis ufør når bistand og overgang uføre ikke er oppfylt`() {
        val konsistens = OvergangArbeidValidering.nårVurderingErKonsistent(
            overgangArbeidTidslinje = Tidslinje(data.overgangArbeidPeriode, data.vurdering()),
            sykdomstidslinje = Tidslinje(data.rettighetsperiode, data.sykdomsvurdering(true)),
            bistandtidslinje = Tidslinje(data.rettighetsperiode, data.bistandsvurdering(false)),
            overgangUføreVilkårTidslinje = Tidslinje(data.rettighetsperiode, data.overgangUføreVilkår(false)),
            uføregradTidslinje = Tidslinje(data.rettighetsperiode, Prosent(50)),
            behandlingsutfall = data.utfall(),
            rettighetsperiode = data.rettighetsperiode
        )

        assertThat(konsistens.segment(data.overgangArbeidFraDato)?.verdi).isTrue()
        assertThat(ugyldigePerioder(konsistens)).isEmpty()
    }

    @Test
    fun `Innvilget 11-17-vurdering er inkonsistent ved oppfylt sykdom og bistand selv med gradert uføre`() {
        val konsistens = OvergangArbeidValidering.nårVurderingErKonsistent(
            overgangArbeidTidslinje = Tidslinje(data.overgangArbeidPeriode, data.vurdering()),
            sykdomstidslinje = Tidslinje(data.rettighetsperiode, data.sykdomsvurdering(true)),
            bistandtidslinje = Tidslinje(data.rettighetsperiode, data.bistandsvurdering(true)),
            overgangUføreVilkårTidslinje = Tidslinje(data.rettighetsperiode, data.overgangUføreVilkår(false)),
            uføregradTidslinje = Tidslinje(data.rettighetsperiode, Prosent(50)),
            behandlingsutfall = data.utfall(),
            rettighetsperiode = data.rettighetsperiode
        )

        assertThat(ugyldigePerioder(konsistens)).containsExactly(data.overgangArbeidPeriode)
    }

    @Test
    fun `Vurdering for delvis ufør bruker med oppfylt sykdom blir inkonsistent fra dagen overgang uføre er oppfylt`() {
        val overgangUførePeriode = Periode(data.overgangArbeidFraDato.plusDays(9), Tid.MAKS)
        val konsistens = OvergangArbeidValidering.nårVurderingErKonsistent(
            overgangArbeidTidslinje = Tidslinje(data.overgangArbeidPeriode, data.vurdering()),
            sykdomstidslinje = Tidslinje(data.rettighetsperiode, data.sykdomsvurdering(true)),
            bistandtidslinje = Tidslinje(data.rettighetsperiode, data.bistandsvurdering(false)),
            overgangUføreVilkårTidslinje = tidslinjeOf(
                Periode(data.overgangArbeidFraDato, overgangUførePeriode.fom.minusDays(1)) to data.overgangUføreVilkår(false),
                overgangUførePeriode to data.overgangUføreVilkår(true)
            ),
            uføregradTidslinje = Tidslinje(data.rettighetsperiode, Prosent(50)),
            behandlingsutfall = data.utfall(),
            rettighetsperiode = data.rettighetsperiode
        )

        assertThat(ugyldigePerioder(konsistens)).containsExactly(overgangUførePeriode)
        assertThat(konsistens.segment(overgangUførePeriode.fom.minusDays(1))?.verdi).isTrue()
    }

    @Test
    fun `Innvilget 11-17-vurdering uten sluttdato blir inkonsistent fra dagen sykdom oppfylles igjen`() {
        val nyOrdinærPeriode = Periode(data.overgangArbeidFraDato.plusDays(9), Tid.MAKS)
        val konsistens = OvergangArbeidValidering.nårVurderingErKonsistent(
            overgangArbeidTidslinje = Tidslinje(data.overgangArbeidPeriode, data.vurdering()),
            sykdomstidslinje = tidslinjeOf(
                Periode(data.overgangArbeidFraDato, nyOrdinærPeriode.fom.minusDays(1)) to data.sykdomsvurdering(false),
                nyOrdinærPeriode to data.sykdomsvurdering(true)
            ),
            bistandtidslinje = Tidslinje(data.rettighetsperiode, data.bistandsvurdering(false)),
            overgangUføreVilkårTidslinje = Tidslinje(data.rettighetsperiode, data.overgangUføreVilkår(false)),
            uføregradTidslinje = Tidslinje.empty(),
            behandlingsutfall = data.utfall(),
            rettighetsperiode = data.rettighetsperiode
        )

        assertThat(ugyldigePerioder(konsistens)).containsExactly(nyOrdinærPeriode)
    }

    @Test
    fun `Innvilget 11-17-vurdering er tillatt etter åtte måneder selv om den åpne overgang uføre-vurderingen fortsatt er innvilgelse`() {
        val overgangUføreVurdering = data.overgangUføreVurdering(true).copy(fom = data.overgangArbeidFraDato)
        val førsteDagEtterÅtteMåneder = data.overgangArbeidFraDato.plusMonths(8)
        val sisteDagMedOvergangUføre = førsteDagEtterÅtteMåneder.minusDays(1)
        val overgangUføreVilkår = OvergangUføreVilkår.vurder(
            OvergangUføreFaktagrunnlag(
                rettighetsperiode = data.rettighetsperiode,
                overgangUføreGrunnlag = OvergangUføreGrunnlag(listOf(overgangUføreVurdering))
            )
        )

        val konsistens = OvergangArbeidValidering.nårVurderingErKonsistent(
            overgangArbeidTidslinje = Tidslinje(data.overgangArbeidPeriode, data.vurdering()),
            sykdomstidslinje = Tidslinje(data.rettighetsperiode, data.sykdomsvurdering(true)),
            bistandtidslinje = Tidslinje(data.rettighetsperiode, data.bistandsvurdering(false)),
            overgangUføreVilkårTidslinje = overgangUføreVilkår,
            uføregradTidslinje = Tidslinje(data.rettighetsperiode, Prosent(50)),
            behandlingsutfall = data.utfall(),
            rettighetsperiode = data.rettighetsperiode
        )

        assertThat(overgangUføreVurdering.tom).isNull()
        assertThat(overgangUføreVurdering.harRettPåAAPMedOvergangUføre()).isTrue()
        assertThat(overgangUføreVilkår.segment(sisteDagMedOvergangUføre)?.verdi?.utfall).isEqualTo(Utfall.OPPFYLT)
        assertThat(overgangUføreVilkår.segment(førsteDagEtterÅtteMåneder)?.verdi?.utfall).isEqualTo(Utfall.IKKE_OPPFYLT)
        assertThat(overgangUføreVilkår.segment(førsteDagEtterÅtteMåneder)?.verdi?.avslagsårsak)
            .isEqualTo(Avslagsårsak.VARIGHET_OVERSKREDET_OVERGANG_UFORE)
        assertThat(konsistens.segment(sisteDagMedOvergangUføre)?.verdi).isFalse()
        assertThat(konsistens.segment(førsteDagEtterÅtteMåneder)?.verdi).isTrue()
        assertThat(ugyldigePerioder(konsistens))
            .containsExactly(Periode(data.overgangArbeidFraDato, sisteDagMedOvergangUføre))
    }

    @Test
    fun `Innvilget vurdering er inkonsistent for delvis ufør med oppfylt sykdom når resultatet for overgang uføre mangler`() {
        val konsistens = OvergangArbeidValidering.nårVurderingErKonsistent(
            overgangArbeidTidslinje = Tidslinje(data.overgangArbeidPeriode, data.vurdering()),
            sykdomstidslinje = Tidslinje(data.rettighetsperiode, data.sykdomsvurdering(true)),
            bistandtidslinje = Tidslinje(data.rettighetsperiode, data.bistandsvurdering(false)),
            overgangUføreVilkårTidslinje = Tidslinje.empty(),
            uføregradTidslinje = Tidslinje(data.rettighetsperiode, Prosent(50)),
            behandlingsutfall = data.utfall(),
            rettighetsperiode = data.rettighetsperiode
        )

        assertThat(ugyldigePerioder(konsistens)).containsExactly(data.overgangArbeidPeriode)
    }

    private fun ugyldigePerioder(konsistens: Tidslinje<Boolean>) =
        konsistens.filter { !it.verdi }.komprimer().perioder().toList()
}

internal class OvergangArbeidTestdata(val behandlingId: BehandlingId = BehandlingId(1)) {
    val overgangArbeidFraDato = LocalDate.now()
    val rettighetsperiode = Periode(overgangArbeidFraDato.minusDays(4), Tid.MAKS)
    val ordinærPeriode = Periode(rettighetsperiode.fom, overgangArbeidFraDato.minusDays(1))
    val overgangArbeidPeriode = Periode(overgangArbeidFraDato, Tid.MAKS)
    private val bruker = Bruker("Z00000")
    private val opprettet = rettighetsperiode.fom.atStartOfDay().toInstant(ZoneOffset.UTC)

    fun utfall(
        nåværendeUtfall: TidligereVurderinger.Behandlingsutfall = TidligereVurderinger.PotensieltOppfylt(null)
    ): Tidslinje<TidligereVurderinger.Behandlingsutfall> = tidslinjeOf(
        ordinærPeriode to TidligereVurderinger.PotensieltOppfylt(RettighetsType.BISTANDSBEHOV),
        overgangArbeidPeriode to nåværendeUtfall
    )

    fun sykdomstidslinje() = tidslinjeOf(
        ordinærPeriode to sykdomsvurdering(true),
        overgangArbeidPeriode to sykdomsvurdering(false).copy(vurderingenGjelderFra = overgangArbeidFraDato)
    )

    fun vurdering(
        brukerRettPåAAP: Boolean = true,
        fom: LocalDate = overgangArbeidFraDato
    ) = OvergangArbeidVurdering(
        begrunnelse = "Vurdering av overgang arbeid",
        brukerRettPåAAP = brukerRettPåAAP,
        vurdertAv = bruker,
        fom = fom,
        tom = null,
        opprettet = opprettet,
        vurdertIBehandling = behandlingId
    )

    fun sykdomsvurdering(erOppfylt: Boolean) = Sykdomsvurdering(
        begrunnelse = "Vurdering av sykdom",
        harSkadeSykdomEllerLyte = erOppfylt,
        erSkadeSykdomEllerLyteVesentligdel = erOppfylt,
        erNedsettelseIArbeidsevneMerEnnHalvparten = erOppfylt,
        erNedsettelseIArbeidsevneMerEnnYrkesskadeGrense = null,
        harNedsattArbeidsevne = if (erOppfylt) ArbeidsevneNedsattValg.JA else ArbeidsevneNedsattValg.NEI,
        yrkesskadeBegrunnelse = null,
        vurderingenGjelderFra = rettighetsperiode.fom,
        vurderingenGjelderTil = null,
        vurdertAv = bruker,
        opprettet = opprettet,
        vurdertIBehandling = behandlingId,
        diagnose = null
    )

    fun bistandsvurdering(erOppfylt: Boolean) = Bistandsvurdering(
        begrunnelse = "Vurdering av bistand",
        erBehovForAktivBehandling = erOppfylt,
        erBehovForArbeidsrettetTiltak = false,
        erBehovForAnnenOppfølging = false,
        overgangBegrunnelse = null,
        skalVurdereAapIOvergangTilArbeid = null,
        vurdertAv = bruker,
        fom = rettighetsperiode.fom,
        tom = null,
        opprettet = opprettet,
        vurdertIBehandling = behandlingId
    )

    fun overgangUføreVilkår(erOppfylt: Boolean) = Vilkårsvurdering(
        utfall = if (erOppfylt) Utfall.OPPFYLT else Utfall.IKKE_OPPFYLT,
        manuellVurdering = true,
        begrunnelse = "Vurdering av overgang uføre",
        avslagsårsak = if (erOppfylt) null else Avslagsårsak.IKKE_RETT_PA_AAP_UNDER_BEHANDLING_AV_UFORE,
        faktagrunnlag = null
    )

    fun overgangUføreVurdering(erOppfylt: Boolean) = OvergangUføreVurdering(
        begrunnelse = "Vurdering av overgang uføre",
        brukerHarSøktOmUføretrygd = true,
        brukerHarFåttVedtakOmUføretrygd = UføreSøknadVedtakResultat.NEI,
        brukerRettPåAAP = erOppfylt,
        vurdertAv = bruker,
        fom = rettighetsperiode.fom,
        tom = null,
        opprettet = opprettet,
        vurdertIBehandling = behandlingId
    )
}
