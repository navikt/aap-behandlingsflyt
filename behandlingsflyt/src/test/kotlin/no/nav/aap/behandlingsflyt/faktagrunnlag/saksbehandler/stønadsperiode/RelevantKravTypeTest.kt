package no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.stønadsperiode

import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Avslagsårsak
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test

class RelevantKravTypeTest {

    @Test
    fun `ny og migrert stønadsperiode krever alltid ny vurdering`() {
        for (definisjon in listOf(Definisjon.AVKLAR_SYKDOM, Definisjon.FASTSETT_BEREGNINGSTIDSPUNKT)) {
            assertThat(RelevantKravType.NY_STØNADSPERIODE.kreverNyVurdering(definisjon)).isTrue()
            assertThat(RelevantKravType.MIGRERT_STØNADSPERIODE.kreverNyVurdering(definisjon)).isTrue()
        }
    }

    @Test
    fun `gjeninntreden krever ny vurdering bare når definisjonen må revurderes etter opphør`() {
        assertThat(Definisjon.AVKLAR_SYKDOM.måRevurderesEtterOpphør).isTrue()
        assertThat(RelevantKravType.GJENINNTREDEN_ETTER_OPPHØR.kreverNyVurdering(Definisjon.AVKLAR_SYKDOM)).isTrue()

        assertThat(Definisjon.FASTSETT_BEREGNINGSTIDSPUNKT.måRevurderesEtterOpphør).isFalse()
        assertThat(
            RelevantKravType.GJENINNTREDEN_ETTER_OPPHØR.kreverNyVurdering(Definisjon.FASTSETT_BEREGNINGSTIDSPUNKT)
        ).isFalse()
    }

    @Test
    fun `gjenopptak krever ny vurdering når stansen var på vilkåret definisjonen vurderer`() {
        val stansPåSykdom = RelevantKravType.GJENOPPTAK_ETTER_STANS(listOf(Avslagsårsak.IKKE_SYKDOM_SKADE_LYTE))

        assertThat(stansPåSykdom.kreverNyVurdering(Definisjon.AVKLAR_SYKDOM)).isTrue()
    }

    @Test
    fun `gjenopptak krever ikke ny vurdering når stansen var på noe annet enn vilkåret definisjonen vurderer`() {
        val stansPåBistand = RelevantKravType.GJENOPPTAK_ETTER_STANS(listOf(Avslagsårsak.IKKE_BEHOV_FOR_OPPFOLGING))

        assertThat(stansPåBistand.kreverNyVurdering(Definisjon.AVKLAR_SYKDOM)).isFalse()
    }

    @Test
    fun `gjenopptak etter stans på flere vilkår krever ny vurdering når ett av dem er definisjonens vilkår`() {
        val stans = RelevantKravType.GJENOPPTAK_ETTER_STANS(
            listOf(Avslagsårsak.IKKE_BEHOV_FOR_OPPFOLGING, Avslagsårsak.IKKE_SYKDOM_SKADE_LYTE)
        )

        assertThat(stans.kreverNyVurdering(Definisjon.AVKLAR_SYKDOM)).isTrue()
    }

    @Test
    fun `gjenopptak krever ikke ny vurdering for definisjon uten vilkår`() {
        assertThat(Definisjon.FASTSETT_BEREGNINGSTIDSPUNKT.vurdererVilkår).isNull()
        val stans = RelevantKravType.GJENOPPTAK_ETTER_STANS(listOf(Avslagsårsak.IKKE_SYKDOM_SKADE_LYTE))

        assertThat(stans.kreverNyVurdering(Definisjon.FASTSETT_BEREGNINGSTIDSPUNKT)).isFalse()
    }

    @Test
    fun `avslag er ikke støttet ennå`() {
        assertThatThrownBy { RelevantKravType.AVSLAG.kreverNyVurdering(Definisjon.AVKLAR_SYKDOM) }
            .isInstanceOf(NotImplementedError::class.java)
    }
}
