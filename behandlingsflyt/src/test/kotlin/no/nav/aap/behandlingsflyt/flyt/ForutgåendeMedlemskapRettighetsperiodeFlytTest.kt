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
 * Prod kjører i dag uten [BehandlingsflytFeature.ForutgaaendeMedlemskapFraDelvurderinger]. Da er forutgående
 * medlemskap automatisk oppfylt for hele den utvidede rettighetsperioden så lenge registerdata dekker den, og steget
 * åpner ikke noe behov. Vilkåret bygges likevel bare fra den manuelle vurderingen, som starter ved opprinnelig fom.
 * Perioden før blir stående som IKKE_VURDERT, og flyten stopper ikke.
 *
 * Med togglen på flettes automatisk og manuell tidslinje, og perioden før blir automatisk oppfylt.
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
            .løsOppholdskrav(nyStartDato)
            .løsAndreStatligeYtelser()

        val medlemskap = hentVilkårsresultat(revurdering.id).finnVilkår(Vilkårtype.MEDLEMSKAP).vilkårsperioder()
        revurdering.medKontekst {
            // Enten stopper flyten på forutgående medlemskap, eller så er hele den utvidede perioden vurdert og oppfylt.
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
