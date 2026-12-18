package no.nav.aap.behandlingsflyt.behandling.underveis.regler

import no.nav.aap.behandlingsflyt.behandling.institusjonsopphold.Institusjonsopphold
import no.nav.aap.behandlingsflyt.behandling.underveis.Kvoter
import no.nav.aap.behandlingsflyt.faktagrunnlag.Faktagrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.rettighetstype.RettighetstypeGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Vilkårsresultat
import no.nav.aap.behandlingsflyt.faktagrunnlag.dokument.arbeid.Meldekort
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.arbeidsevne.ArbeidsevneGrunnlag
import no.nav.aap.meldeplikt.MeldepliktGrunnlag
import no.nav.aap.meldeplikt.OverstyringMeldepliktGrunnlag
import no.nav.aap.meldeplikt.VedtakMedRett
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.verdityper.dokument.JournalpostId
import java.time.LocalDate

data class UnderveisInput(
    val periodeForVurdering: Periode,
    val vilkårsresultat: Vilkårsresultat,
    val opptrappingPerioder: List<Periode>,
    val meldekort: List<Meldekort>,
    val innsendingsTidspunkt: Map<LocalDate, JournalpostId>,
    val dødsdato: LocalDate? = null,
    val kvoter: Kvoter,
    val institusjonsopphold: List<Institusjonsopphold>,
    val arbeidsevneGrunnlag: ArbeidsevneGrunnlag,
    val meldepliktGrunnlag: MeldepliktGrunnlag,
    val overstyringMeldepliktGrunnlag: OverstyringMeldepliktGrunnlag,
    val meldeperioder: List<Periode>,
    val vedtaksdatoFørstegangsbehandling: LocalDate?,
    val rettighetstypeGrunnlag: RettighetstypeGrunnlag?,
    /** `null` når meldeplikt ikke skal vurderes ut fra vedtakshistorikken (toggle av). */
    val vedtakshistorikk: List<VedtakMedRett>? = null,
    /**
     * Datoen behandlingen som vurderes, regnes som vedtatt. Den er ikke med i [vedtakshistorikk] før vedtaket er
     * fattet, men styrer meldeplikten for meldeperioder som starter etter denne datoen.
     */
    val antattVedtaksdato: LocalDate? = null,
) : Faktagrunnlag