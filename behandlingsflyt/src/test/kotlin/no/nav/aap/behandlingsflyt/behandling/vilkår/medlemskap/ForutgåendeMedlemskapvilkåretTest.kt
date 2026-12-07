package no.nav.aap.behandlingsflyt.behandling.vilkår.medlemskap

import no.nav.aap.behandlingsflyt.behandling.lovvalg.ForutgåendeMedlemskapFaktaGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Utfall
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Vilkårsresultat
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Vilkårtype
import no.nav.aap.behandlingsflyt.faktagrunnlag.lovvalgmedlemskap.ManuellVurderingForForutgåendeMedlemskap
import no.nav.aap.behandlingsflyt.faktagrunnlag.lovvalgmedlemskap.utenlandsopphold.UtenlandsOppholdData
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.test.april
import no.nav.aap.behandlingsflyt.test.desember
import no.nav.aap.behandlingsflyt.test.januar
import no.nav.aap.behandlingsflyt.test.juli
import no.nav.aap.behandlingsflyt.test.juni
import no.nav.aap.behandlingsflyt.test.mars
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Bruker
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime

class ForutgåendeMedlemskapvilkåretTest {
    private val rettighetsperiode = Periode(1 januar 2026, 31 desember 2026)

    @Test
    fun `delvurdering som kan behandles automatisk gir oppfylt`() {
        val perioder = vurderPerioder(grunnlag(delvurdering(true)))

        assertThat(perioder).containsExactly(rettighetsperiode to Utfall.OPPFYLT)
    }

    @Test
    fun `delvurdering som ikke kan behandles automatisk gir ikke vurdert`() {
        val perioder = vurderPerioder(grunnlag(delvurdering(false)))

        assertThat(perioder).containsExactly(rettighetsperiode to Utfall.IKKE_VURDERT)
    }

    @Test
    fun `uten delvurderinger er vilkåret ikke vurdert`() {
        val perioder = vurderPerioder(grunnlag())

        assertThat(perioder).containsExactly(rettighetsperiode to Utfall.IKKE_VURDERT)
    }

    @Test
    fun `manglende søknad gir ikke relevant selv om delvurdering er oppfylt`() {
        val perioder = vurderPerioder(grunnlag(delvurdering(true), søknad = null))

        assertThat(perioder).containsExactly(rettighetsperiode to Utfall.IKKE_RELEVANT)
    }

    @Test
    fun `hver delvurdering gjelder fra sin relevante dato til neste delvurdering`() {
        val perioder = vurderPerioder(
            grunnlag(delvurdering(true, rettighetsperiode.fom), delvurdering(false, 1 juli 2026))
        )

        assertThat(perioder).containsExactly(
            Periode(rettighetsperiode.fom, 30 juni 2026) to Utfall.OPPFYLT,
            Periode(1 juli 2026, rettighetsperiode.tom) to Utfall.IKKE_VURDERT,
        )
    }

    @Test
    fun `delvurderingene sorteres på relevant dato uavhengig av rekkefølge`() {
        val perioder = vurderPerioder(
            grunnlag(delvurdering(false, 1 juli 2026), delvurdering(true, rettighetsperiode.fom))
        )

        assertThat(perioder).containsExactly(
            Periode(rettighetsperiode.fom, 30 juni 2026) to Utfall.OPPFYLT,
            Periode(1 juli 2026, rettighetsperiode.tom) to Utfall.IKKE_VURDERT,
        )
    }

    @Test
    fun `manuell vurdering overstyrer kun sin periode og delvurderingene gjelder ellers`() {
        val perioder = vurderPerioder(
            grunnlag(
                delvurdering(true, rettighetsperiode.fom),
                delvurdering(false, 1 juli 2026),
                manuelleVurderinger = listOf(
                    manuellVurdering(harForutgåendeMedlemskap = false, fom = 1 april 2026),
                    manuellVurdering(harForutgåendeMedlemskap = true, fom = 1 juli 2026),
                ),
            )
        )

        assertThat(perioder).containsExactly(
            Periode(rettighetsperiode.fom, 31 mars 2026) to Utfall.OPPFYLT,
            Periode(1 april 2026, 30 juni 2026) to Utfall.IKKE_OPPFYLT,
            Periode(1 juli 2026, rettighetsperiode.tom) to Utfall.OPPFYLT,
        )
    }

    private fun vurderPerioder(grunnlag: ForutgåendeMedlemskapFaktaGrunnlag): List<Pair<Periode, Utfall>> {
        val vilkårsresultat = Vilkårsresultat()
        ForutgåendeMedlemskapvilkåret(vilkårsresultat, rettighetsperiode, brukDelvurderinger = true).vurder(grunnlag)

        return vilkårsresultat.finnVilkår(Vilkårtype.MEDLEMSKAP).vilkårsperioder().map { it.periode to it.utfall }
    }

    private fun delvurdering(
        kanBehandlesAutomatisk: Boolean,
        relevantDato: LocalDate = rettighetsperiode.fom,
    ) = ForutgåendeDelvurderingerGrunnlag(
        kanBehandlesAutomatisk = kanBehandlesAutomatisk,
        tilhørighetVurdering = emptyList(),
        relevantDato = relevantDato,
        vurdertIBehandling = BehandlingId(1L),
    )

    private fun manuellVurdering(harForutgåendeMedlemskap: Boolean, fom: LocalDate) =
        ManuellVurderingForForutgåendeMedlemskap(
            begrunnelse = "begrunnelse",
            harForutgåendeMedlemskap = harForutgåendeMedlemskap,
            varMedlemMedNedsattArbeidsevne = null,
            medlemMedUnntakAvMaksFemAar = null,
            vurdertAv = Bruker("saksbehandler"),
            vurdertTidspunkt = LocalDateTime.of(2026, 1, 1, 12, 0),
            vurdertIBehandling = BehandlingId(1L),
            fom = fom,
        )

    private fun grunnlag(
        vararg delvurderinger: ForutgåendeDelvurderingerGrunnlag,
        manuelleVurderinger: List<ManuellVurderingForForutgåendeMedlemskap> = emptyList(),
        søknad: UtenlandsOppholdData? = UtenlandsOppholdData(
            harBoddINorgeSiste5År = true,
            harArbeidetINorgeSiste5År = true,
            arbeidetUtenforNorgeFørSykdom = false,
            iTilleggArbeidUtenforNorge = false,
            utenlandsOpphold = null,
        ),
    ) = ForutgåendeMedlemskapFaktaGrunnlag.fra(
        forutgåendeMedlemskapGrunnlag = null,
        personopplysningGrunnlag = null,
        nyeSoknadGrunnlag = søknad,
        delvurderinger = delvurderinger.toList(),
    ).copy(manuelleVurderinger = manuelleVurderinger)
}
