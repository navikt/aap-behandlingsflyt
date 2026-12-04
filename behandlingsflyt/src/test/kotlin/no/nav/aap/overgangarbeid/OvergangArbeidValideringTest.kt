package no.nav.aap.overgangarbeid

import no.nav.aap.behandlingsflyt.behandling.vilkår.TidligereVurderinger
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.RettighetsType
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.overgangufore.OvergangUføreVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.overgangufore.UføreSøknadVedtakResultat
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.ArbeidsevneNedsattValg
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.Sykdomsvurdering
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.test.desember
import no.nav.aap.behandlingsflyt.test.november
import no.nav.aap.bistandsbehov.Bistandsvurdering
import no.nav.aap.komponenter.tidslinje.Tidslinje
import no.nav.aap.komponenter.tidslinje.tidslinjeOf
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Bruker
import no.nav.aap.komponenter.verdityper.Prosent
import no.nav.aap.komponenter.verdityper.Tid
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate

class OvergangArbeidValideringTest {
    private val data = OvergangArbeidTestdata()

    @Test
    fun `Nei-vurdering er tillatt uten forutgående AAP eller oppfylte krav til overgang arbeid`() {
        val konsistens = OvergangArbeidValidering.nårVurderingErKonsistent(
            overgangArbeidTidslinje = Tidslinje(
                data.rettighetsperiode,
                data.vurdering(brukerRettPåAAP = false, fom = data.rettighetsperiode.fom)
            ),
            sykdomstidslinje = Tidslinje(data.rettighetsperiode, data.sykdomsvurdering(true)),
            bistandtidslinje = Tidslinje(data.rettighetsperiode, data.bistandsvurdering(true)),
            overgangUføretidslinje = Tidslinje(data.rettighetsperiode, data.overgangUføreVurdering(true)),
            uføregradTidslinje = Tidslinje(data.rettighetsperiode, Prosent(0)),
            behandlingsutfall = Tidslinje(data.rettighetsperiode, TidligereVurderinger.PotensieltOppfylt(null)),
            rettighetsperiode = data.rettighetsperiode
        )

        assertThat(konsistens.segment(data.rettighetsperiode.fom)?.verdi).isTrue()
        assertThat(ugyldigePerioder(konsistens)).isEmpty()
    }

    @Test
    fun `Skal ikke tillate 11-17 vurdering samtidig som 11-5 oppfylt når bruker ikke er ufør`() {
        val konsistens = OvergangArbeidValidering.nårVurderingErKonsistent(
            overgangArbeidTidslinje = Tidslinje(
                data.rettighetsperiode,
                data.vurdering(fom = data.rettighetsperiode.fom)
            ),
            sykdomstidslinje = data.sykdomstidslinje(),
            bistandtidslinje = Tidslinje(data.rettighetsperiode, data.bistandsvurdering(false)),
            overgangUføretidslinje = Tidslinje(data.rettighetsperiode, data.overgangUføreVurdering(false)),
            uføregradTidslinje = Tidslinje.empty(),
            behandlingsutfall = data.utfall(),
            rettighetsperiode = data.rettighetsperiode
        )

        assertThat(ugyldigePerioder(konsistens)).containsExactly(data.ordinærPeriode)
    }

    @Test
    fun `Ja-vurdering for 11-17 krever minst én tidligere dag med ordinær AAP`() {
        val konsistens = OvergangArbeidValidering.nårVurderingErKonsistent(
            overgangArbeidTidslinje = Tidslinje(data.overgangsperiode, data.vurdering()),
            sykdomstidslinje = data.sykdomstidslinje(),
            bistandtidslinje = Tidslinje(data.rettighetsperiode, data.bistandsvurdering(false)),
            overgangUføretidslinje = Tidslinje(data.rettighetsperiode, data.overgangUføreVurdering(false)),
            uføregradTidslinje = Tidslinje.empty(),
            behandlingsutfall = Tidslinje(data.rettighetsperiode, TidligereVurderinger.PotensieltOppfylt(null)),
            rettighetsperiode = data.rettighetsperiode
        )

        assertThat(ugyldigePerioder(konsistens)).containsExactly(data.overgangsperiode)
    }

    @Test
    fun `Kan ikke vurdere 11-17 til oppfylt uten minst én dag med forutgående AAP`() {
        val førsteDag = Periode(data.overgangsdato.minusDays(1), data.overgangsdato.minusDays(1))
        val konsistens = OvergangArbeidValidering.nårVurderingErKonsistent(
            overgangArbeidTidslinje = Tidslinje(
                Periode(førsteDag.fom, Tid.MAKS),
                data.vurdering(fom = førsteDag.fom)
            ),
            sykdomstidslinje = Tidslinje(data.rettighetsperiode, data.sykdomsvurdering(false)),
            bistandtidslinje = Tidslinje(data.rettighetsperiode, data.bistandsvurdering(false)),
            overgangUføretidslinje = Tidslinje(data.rettighetsperiode, data.overgangUføreVurdering(false)),
            uføregradTidslinje = Tidslinje.empty(),
            behandlingsutfall = tidslinjeOf(
                førsteDag to TidligereVurderinger.PotensieltOppfylt(RettighetsType.BISTANDSBEHOV),
                data.overgangsperiode to TidligereVurderinger.PotensieltOppfylt(null)
            ),
            rettighetsperiode = data.rettighetsperiode
        )

        assertThat(ugyldigePerioder(konsistens)).containsExactly(førsteDag)
        assertThat(konsistens.segment(data.overgangsdato)?.verdi).isTrue()
    }

    @Test
    fun `Ja-vurdering er er tillatt ved oppfylt sykdom og 50 prosent ufør når bistand og overgang uføre ikke er oppfylt`() {
        val konsistens = OvergangArbeidValidering.nårVurderingErKonsistent(
            overgangArbeidTidslinje = Tidslinje(data.overgangsperiode, data.vurdering()),
            sykdomstidslinje = Tidslinje(data.rettighetsperiode, data.sykdomsvurdering(true)),
            bistandtidslinje = Tidslinje(data.rettighetsperiode, data.bistandsvurdering(false)),
            overgangUføretidslinje = Tidslinje(data.rettighetsperiode, data.overgangUføreVurdering(false)),
            uføregradTidslinje = Tidslinje(data.rettighetsperiode, Prosent(50)),
            behandlingsutfall = data.utfall(),
            rettighetsperiode = data.rettighetsperiode
        )

        assertThat(konsistens.segment(data.overgangsdato)?.verdi).isTrue()
        assertThat(ugyldigePerioder(konsistens)).isEmpty()
    }

    @Test
    fun `Ja-vurdering er inkonsistent ved oppfylt sykdom og bistand selv med gradert uføre`() {
        val konsistens = OvergangArbeidValidering.nårVurderingErKonsistent(
            overgangArbeidTidslinje = Tidslinje(data.overgangsperiode, data.vurdering()),
            sykdomstidslinje = Tidslinje(data.rettighetsperiode, data.sykdomsvurdering(true)),
            bistandtidslinje = Tidslinje(data.rettighetsperiode, data.bistandsvurdering(true)),
            overgangUføretidslinje = Tidslinje(data.rettighetsperiode, data.overgangUføreVurdering(false)),
            uføregradTidslinje = Tidslinje(data.rettighetsperiode, Prosent(50)),
            behandlingsutfall = data.utfall(),
            rettighetsperiode = data.rettighetsperiode
        )

        assertThat(ugyldigePerioder(konsistens)).containsExactly(data.overgangsperiode)
    }

    @Test
    fun `Delvis ufør med oppfylt sykdom blir inkonsistent fra dagen overgang uføre er oppfylt`() {
        val overgangUførePeriode = Periode(10 desember 2026, Tid.MAKS)
        val konsistens = OvergangArbeidValidering.nårVurderingErKonsistent(
            overgangArbeidTidslinje = Tidslinje(data.overgangsperiode, data.vurdering()),
            sykdomstidslinje = Tidslinje(data.rettighetsperiode, data.sykdomsvurdering(true)),
            bistandtidslinje = Tidslinje(data.rettighetsperiode, data.bistandsvurdering(false)),
            overgangUføretidslinje = tidslinjeOf(
                Periode(data.overgangsdato, overgangUførePeriode.fom.minusDays(1)) to data.overgangUføreVurdering(false),
                overgangUførePeriode to data.overgangUføreVurdering(true).copy(fom = overgangUførePeriode.fom)
            ),
            uføregradTidslinje = Tidslinje(data.rettighetsperiode, Prosent(50)),
            behandlingsutfall = data.utfall(),
            rettighetsperiode = data.rettighetsperiode
        )

        assertThat(ugyldigePerioder(konsistens)).containsExactly(overgangUførePeriode)
        assertThat(konsistens.segment(overgangUførePeriode.fom.minusDays(1))?.verdi).isTrue()
    }

    @Test
    fun `Ja-vurdering uten sluttdato blir inkonsistent fra dagen sykdom oppfylles igjen`() {
        val nyOrdinærPeriode = Periode(10 desember 2026, Tid.MAKS)
        val konsistens = OvergangArbeidValidering.nårVurderingErKonsistent(
            overgangArbeidTidslinje = Tidslinje(data.overgangsperiode, data.vurdering()),
            sykdomstidslinje = tidslinjeOf(
                Periode(data.overgangsdato, nyOrdinærPeriode.fom.minusDays(1)) to data.sykdomsvurdering(false),
                nyOrdinærPeriode to data.sykdomsvurdering(true)
            ),
            bistandtidslinje = Tidslinje(data.rettighetsperiode, data.bistandsvurdering(false)),
            overgangUføretidslinje = Tidslinje(data.rettighetsperiode, data.overgangUføreVurdering(false)),
            uføregradTidslinje = Tidslinje.empty(),
            behandlingsutfall = data.utfall(),
            rettighetsperiode = data.rettighetsperiode
        )

        assertThat(ugyldigePerioder(konsistens)).containsExactly(nyOrdinærPeriode)
    }

    private fun ugyldigePerioder(konsistens: Tidslinje<Boolean>) =
        konsistens.filter { !it.verdi }.komprimer().perioder().toList()
}

internal class OvergangArbeidTestdata(val behandlingId: BehandlingId = BehandlingId(1)) {
    val rettighetsperiode = Periode(27 november 2026, Tid.MAKS)
    val overgangsdato = 1 desember 2026
    val ordinærPeriode = Periode(rettighetsperiode.fom, overgangsdato.minusDays(1))
    val overgangsperiode = Periode(overgangsdato, Tid.MAKS)
    private val bruker = Bruker("Z00000")
    private val opprettet = Instant.parse("2026-11-27T12:00:00Z")

    fun utfall(
        nåværendeUtfall: TidligereVurderinger.Behandlingsutfall = TidligereVurderinger.PotensieltOppfylt(null)
    ): Tidslinje<TidligereVurderinger.Behandlingsutfall> = tidslinjeOf(
        ordinærPeriode to TidligereVurderinger.PotensieltOppfylt(RettighetsType.BISTANDSBEHOV),
        overgangsperiode to nåværendeUtfall
    )

    fun sykdomstidslinje() = tidslinjeOf(
        ordinærPeriode to sykdomsvurdering(true),
        overgangsperiode to sykdomsvurdering(false).copy(vurderingenGjelderFra = overgangsdato)
    )

    fun vurdering(
        brukerRettPåAAP: Boolean = true,
        fom: LocalDate = overgangsdato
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
