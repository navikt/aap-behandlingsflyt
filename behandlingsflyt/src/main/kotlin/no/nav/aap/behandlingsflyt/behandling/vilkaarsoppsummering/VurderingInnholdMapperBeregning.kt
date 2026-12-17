package no.nav.aap.behandlingsflyt.behandling.vilkaarsoppsummering

import no.nav.aap.behandlingsflyt.behandling.vilkår.inntektsbortfall.InntektsbortfallKanBehandlesAutomatisk
import no.nav.aap.barnetillegg.BarnIdentifikator
import no.nav.aap.barnetillegg.VurdertBarn.ForeldreansvarVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.yrkesskade.Yrkesskader
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.beregning.BeregningstidspunktVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.beregning.InntektsbortfallVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.beregning.ManuellInntektVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.beregning.YrkesskadeBeløpVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.Yrkesskadevurdering

internal fun BeregningstidspunktVurdering.tilInnhold() = BeregningstidspunktInnhold(
    begrunnelse = begrunnelse,
    nedsattArbeidsevneDato = nedsattArbeidsevneEllerStudieevneDato,
    årsak = årsak,
    ytterligereNedsattBegrunnelse = ytterligereNedsattBegrunnelse,
    ytterligereNedsattArbeidsevneDato = ytterligereNedsattArbeidsevneDato,
    ytterligereNedsattÅrsak = ytterligereNedsattÅrsak,
)

internal fun YrkesskadeBeløpVurdering.tilInnhold(registrerte: Yrkesskader?) = YrkesskadeinntektInnhold(
    begrunnelse = begrunnelse,
    referanse = referanse,
    antattÅrligInntekt = antattÅrligInntekt.verdi,
    yrkesskade = registrerte?.yrkesskader.orEmpty().firstOrNull { it.ref == referanse }?.let { skade ->
        YrkesskadeSakInnhold(
            ref = skade.ref,
            erTilknyttet = true,
            kilde = skade.kildesystem,
            saksnummer = skade.saksnummer,
            skadedato = skade.skadedato,
            manuellYrkesskadeDato = null,
            vedtaksdato = skade.vedtaksdato,
            skadeart = skade.skadeart,
            diagnose = skade.diagnose,
            skadekombinasjoner = skade.skadekombinasjoner,
            skadekombinasjonerTekst = skade.skadekombinasjonerTekst,
        )
    },
)

internal fun ManuellInntektVurdering.tilInnhold() =
    ManuellInntektInnhold(begrunnelse, år.value, belop?.verdi, eøsBeløp?.verdi, ferdigLignetPGI?.verdi)

internal fun InntektsbortfallVurdering.tilInnhold(grunnlag: InntektsbortfallKanBehandlesAutomatisk?) =
    InntektsbortfallInnhold(
        begrunnelse, rettTilUttak,
        grunnlag?.let {
            InntektsbortfallGrunnlagInnhold(
                it.under62ÅrVedSøknadstidspunkt.alder, it.under62ÅrVedSøknadstidspunkt.resultat,
                it.inntektSiste3ÅrOver3G.gverdi.verdi(), it.inntektSiste3ÅrOver3G.resultat,
                it.inntektSisteÅrOver1G.gverdi.verdi(), it.inntektSisteÅrOver1G.resultat,
            )
        }
    )

internal fun ForeldreansvarVurdering.tilInnhold(barn: BarnIdentifikator, erFolkeregisterbarn: Boolean) = when (barn) {
    is BarnIdentifikator.BarnIdent -> BarnetilleggInnhold(
        begrunnelse, harForeldreAnsvar, erFosterforelder,
        ident = barn.ident.identifikator, navn = barn.navn, fødselsdato = barn.fødselsdato?.toLocalDate(),
        erFolkeregisterbarn = erFolkeregisterbarn
    )

    is BarnIdentifikator.NavnOgFødselsdato -> BarnetilleggInnhold(
        begrunnelse, harForeldreAnsvar, erFosterforelder,
        ident = null, navn = barn.navn, fødselsdato = barn.fødselsdato.toLocalDate(),
        erFolkeregisterbarn = erFolkeregisterbarn
    )
}

internal fun Yrkesskadevurdering.tilInnhold(registrerte: Yrkesskader?, oppgittISøknad: Boolean?) = YrkesskadeInnhold(
    begrunnelse = begrunnelse,
    erÅrsakssammenheng = erÅrsakssammenheng,
    andelAvNedsettelsen = andelAvNedsettelsen?.prosentverdi(),
    oppgittYrkesskadeISøknad = oppgittISøknad,
    yrkesskader = registrerte?.yrkesskader.orEmpty().map { skade ->
        val relevantSak = relevanteSaker.firstOrNull { it.referanse == skade.ref }
        YrkesskadeSakInnhold(
            ref = skade.ref,
            erTilknyttet = relevantSak != null,
            kilde = skade.kildesystem,
            saksnummer = skade.saksnummer,
            skadedato = skade.skadedato,
            manuellYrkesskadeDato = relevantSak?.manuellYrkesskadeDato,
            vedtaksdato = skade.vedtaksdato,
            skadeart = skade.skadeart,
            diagnose = skade.diagnose,
            skadekombinasjoner = skade.skadekombinasjoner,
            skadekombinasjonerTekst = skade.skadekombinasjonerTekst,
        )
    },
)
