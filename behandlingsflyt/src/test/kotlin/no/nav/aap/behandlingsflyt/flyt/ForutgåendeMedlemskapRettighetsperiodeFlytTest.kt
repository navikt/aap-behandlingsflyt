package no.nav.aap.behandlingsflyt.flyt

import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løsning.AvklarPeriodisertOverstyrtForutgåendeMedlemskapLøsning
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Vilkårtype
import no.nav.aap.behandlingsflyt.faktagrunnlag.lovvalgmedlemskap.PeriodisertManuellVurderingForForutgåendeMedlemskapDto
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.kontrakt.behandling.Status
import no.nav.aap.behandlingsflyt.kontrakt.statistikk.Vurderingsbehov
import no.nav.aap.behandlingsflyt.test.FakeUnleashBaseWithDefaultDisabled
import no.nav.aap.behandlingsflyt.unleash.BehandlingsflytFeature
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

/**
 * Uten [BehandlingsflytFeature.ForutgaaendeMedlemskapFraDelvurderinger] blir perioden før opprinnelig start stående som
 * IKKE_VURDERT når den manuelle vurderingen overstyrer en automatisk oppfylt periode.
 */
class ForutgåendeMedlemskapRettighetsperiodeFlytTest :
    AbstraktFlytOrkestratorTest(ForutgåendeMedlemskapFraDelvurderingerUnleash::class) {

    @Test
    fun `rettighetsperiode satt tilbake i tid etter manuell overstyring av automatisk forutgående medlemskap gir vurdert periode før`() {
        val (sak, behandling) = sendInnFørsteSøknad(person = TestPersoner.PERSON_MED_FORUTGÅENDE_MEDLEMSKAP())
        val førstegangsbehandling = behandling
            .løsFramTilForutgåendeMedlemskap(sak.rettighetsperiode.fom)
            .løsAvklaringsBehov(
                AvklarPeriodisertOverstyrtForutgåendeMedlemskapLøsning(
                    løsningerForPerioder = listOf(
                        PeriodisertManuellVurderingForForutgåendeMedlemskapDto(
                            fom = sak.rettighetsperiode.fom,
                            tom = null,
                            begrunnelse = "manuell vurdering",
                            harForutgåendeMedlemskap = true,
                            varMedlemMedNedsattArbeidsevne = null,
                            medlemMedUnntakAvMaksFemAar = null
                        )
                    ),
                )
            )
            .løsOppholdskrav(sak.rettighetsperiode.fom)
            .løsAndreStatligeYtelser()
            .løsForeslåVedtak()
            .fattVedtak()
            .løsVedtaksbrev()
        assertThat(førstegangsbehandling.status()).isEqualTo(Status.AVSLUTTET)

        val nyStartDato = sak.rettighetsperiode.fom.minusMonths(1)
        val revurdering = sak.opprettManuellRevurdering(listOf(Vurderingsbehov.VURDER_RETTIGHETSPERIODE))
            .løsRettighetsperiode(nyStartDato)
            .løsSykdom(nyStartDato)
            .løsBistand(nyStartDato)
            .løsSykdomsvurderingBrev()
            .bekreftVurderinger()
            .løsBeregningstidspunkt()
            .løsFastsettManuellInntekt()
            .løsOppholdskrav(nyStartDato)
            .løsAndreStatligeYtelser()

        val medlemskap = hentVilkårsresultat(revurdering.id).finnVilkår(Vilkårtype.MEDLEMSKAP).vilkårsperioder()
        revurdering.medKontekst {
            val stopperPåForutgående =
                avklaringsbehovSomMåLøses.any { it.definisjon == Definisjon.AVKLAR_FORUTGÅENDE_MEDLEMSKAP }
            val heleperiodenOppfylt = medlemskap.minOf { it.periode.fom } == nyStartDato && medlemskap.all { it.erOppfylt() }
            assertThat(stopperPåForutgående || heleperiodenOppfylt)
                .describedAs("Vilkårsperioder for medlemskap: ${medlemskap.map { "${it.periode} ${it.utfall}" }}")
                .isTrue()
        }
    }
}

object ForutgåendeMedlemskapFraDelvurderingerUnleash : FakeUnleashBaseWithDefaultDisabled(
    enabledFlags = listOf(BehandlingsflytFeature.ForutgaaendeMedlemskapFraDelvurderinger)
)
