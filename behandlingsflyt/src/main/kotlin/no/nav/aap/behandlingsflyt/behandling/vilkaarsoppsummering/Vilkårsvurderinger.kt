package no.nav.aap.behandlingsflyt.behandling.vilkaarsoppsummering

import no.nav.aap.bistandsbehov.BistandRepository
import no.nav.aap.behandlingsflyt.behandling.oppholdskrav.OppholdskravGrunnlagRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.medlemskap.ForutgåendeMedlemskapRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.medlemskap.LovvalgMedlemskapRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.PeriodisertVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.arbeidsevne.ArbeidsevneRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.arbeidsopptrapping.ArbeidsopptrappingRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.etableringegenvirksomhet.EtableringEgenVirksomhetRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.etableringegenvirksomhet.tilNyttFormat
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.overgangufore.OvergangUføreRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.ArbeidsevneNedsattValg
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.SykdomRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.SykepengerErstatningRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdomsvurderingbrev.SykdomsvurderingForBrevRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.vedtakslengde.VedtakslengdeGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.vedtakslengde.VedtakslengdeRepository
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.Behandling
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.SakRepository
import no.nav.aap.komponenter.repository.RepositoryProvider
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Tid
import no.nav.aap.meldeplikt.MeldepliktRepository
import no.nav.aap.overgangarbeid.OvergangArbeidRepository
import no.nav.aap.student.StudentRepository
import java.time.LocalDate
import java.time.format.DateTimeFormatter

internal class Vilkårsvurderinger(
    private val repositories: RepositoryProvider,
    private val definisjon: Definisjon,
    private val visVedtakslengdeBeslutninger: Boolean
) {
    // AVKLAR_STUDENT er utfaset, men gamle behandlinger kan ha vurderinger under den.
    @Suppress("DEPRECATION")
    private fun erStudent() = definisjon == Definisjon.AVKLAR_STUDENT

    private fun student(id: BehandlingId) =
        repositories.provide<StudentRepository>().hentHvisEksisterer(id)?.vurderinger.orEmpty()
            .map { it.tilOppsummering(oppfylt(it.erOppfylt()), it.begrunnelse, it.tilInnhold()) }

    fun hent(behandling: Behandling): List<Oppsummeringsvurdering> {
        val id = behandling.id
        if (erStudent()) return student(id)
        return when (definisjon) {
            Definisjon.AVKLAR_SYKDOM -> sykdom(id)

            Definisjon.AVKLAR_BISTANDSBEHOV ->
                repositories.provide<BistandRepository>().hentHvisEksisterer(id)?.vurderinger.orEmpty().map {
                    it.tilOppsummering(
                        oppfylt(it.erBehovForBistand()),
                        slåSammen(it.begrunnelse, it.overgangBegrunnelse),
                        it.tilInnhold()
                    )
                }

            Definisjon.AVKLAR_LOVVALG_MEDLEMSKAP, Definisjon.MANUELL_OVERSTYRING_LOVVALG ->
                repositories.provide<LovvalgMedlemskapRepository>().hentHvisEksisterer(id)?.vurderinger.orEmpty()
                    .filter { it.overstyrt == (definisjon == Definisjon.MANUELL_OVERSTYRING_LOVVALG) }
                    .map {
                        it.tilOppsummering(
                            oppfylt(!it.lovvalgslandErAnnetLandIEØSEllerLandMedAvtale() && it.medlemIFolketrygd()),
                            slåSammen(
                                it.lovvalg.begrunnelse.takeIf(String::isNotBlank)?.let { tekst -> "Lovvalg: $tekst" },
                                it.medlemskap?.begrunnelse?.takeIf(String::isNotBlank)
                                    ?.let { tekst -> "Medlemskap: $tekst" }
                            ),
                            it.tilInnhold()
                        )
                    }

            Definisjon.AVKLAR_FORUTGÅENDE_MEDLEMSKAP, Definisjon.MANUELL_OVERSTYRING_MEDLEMSKAP ->
                repositories.provide<ForutgåendeMedlemskapRepository>().hentHvisEksisterer(id)?.vurderinger.orEmpty()
                    .filter { it.overstyrt == (definisjon == Definisjon.MANUELL_OVERSTYRING_MEDLEMSKAP) }
                    .map { it.tilOppsummering(oppfylt(it.oppfyllerForutgåendeMedlemskap()), it.begrunnelse, it.tilInnhold()) }

            Definisjon.AVKLAR_OVERGANG_ARBEID ->
                repositories.provide<OvergangArbeidRepository>().hentHvisEksisterer(id)?.vurderinger.orEmpty().map {
                    it.tilOppsummering(oppfylt(it.brukerRettPåAAP), it.begrunnelse, it.tilInnhold())
                }

            Definisjon.AVKLAR_OVERGANG_UFORE ->
                repositories.provide<OvergangUføreRepository>().hentHvisEksisterer(id)?.vurderinger.orEmpty().map {
                    it.tilOppsummering(oppfylt(it.harRettPåAAPMedOvergangUføre()), it.begrunnelse, it.tilInnhold())
                }

            Definisjon.AVKLAR_SYKEPENGEERSTATNING ->
                repositories.provide<SykepengerErstatningRepository>().hentHvisEksisterer(id)?.vurderinger.orEmpty()
                    .map { it.tilOppsummering(oppfylt(it.harRettPå), it.begrunnelse, it.tilInnhold()) }

            Definisjon.AVKLAR_STUDENT_V2 -> student(id)

            Definisjon.AVKLAR_OPPHOLDSKRAV ->
                repositories.provide<OppholdskravGrunnlagRepository>().hentHvisEksisterer(id)
                    ?.somPeriodiserteVurderinger().orEmpty()
                    .map { it.tilOppsummering(oppfylt(it.oppfylt), it.begrunnelse, it.tilInnhold()) }

            Definisjon.FRITAK_MELDEPLIKT ->
                repositories.provide<MeldepliktRepository>().hentHvisEksisterer(id)?.vurderinger.orEmpty()
                    .map { it.tilOppsummering(oppfylt(it.harFritak), it.begrunnelse, it.tilInnhold()) }

            Definisjon.FASTSETT_ARBEIDSEVNE ->
                repositories.provide<ArbeidsevneRepository>().hentHvisEksisterer(id)?.vurderinger.orEmpty()
                    .map { it.tilOppsummering(null, it.begrunnelse, it.tilInnhold()) }

            Definisjon.ARBEIDSOPPTRAPPING ->
                repositories.provide<ArbeidsopptrappingRepository>().hentHvisEksisterer(id)?.vurderinger.orEmpty()
                    .map {
                        it.tilOppsummering(
                            oppfylt(it.reellMulighetTilOpptrapping && it.rettPaaAAPIOpptrapping),
                            it.begrunnelse,
                            it.tilInnhold()
                        )
                    }

            Definisjon.ETABLERING_EGEN_VIRKSOMHET ->
                repositories.provide<EtableringEgenVirksomhetRepository>().hentHvisEksisterer(id)?.vurderinger.orEmpty()
                    .tilNyttFormat()
                    .map {
                        it.tilOppsummering(oppfylt(it.evaluerVirksomhetVurdering()), it.begrunnelse, it.tilInnhold())
                    }

            Definisjon.AVKLAR_VEDTAKSLENGDE -> vedtakslengde(behandling)

            Definisjon.SKRIV_SYKDOMSVURDERING_BREV ->
                listOfNotNull(repositories.provide<SykdomsvurderingForBrevRepository>().hent(id))
                    .filter { !it.vurdering.isNullOrBlank() }.map {
                        Oppsummeringsvurdering(
                            null, null, it.vurdering.orEmpty(), it.vurdertAv,
                            it.vurdertTidspunkt.tilInstant(), it.behandlingId
                        )
                    }

            else -> ØvrigeVilkårsvurderinger(repositories).hent(definisjon, behandling)
        }
    }

    private fun sykdom(id: BehandlingId): List<Oppsummeringsvurdering> =
        repositories.provide<SykdomRepository>().hentHvisEksisterer(id)?.sykdomsvurderinger.orEmpty().map {
            it.tilOppsummering(
                when {
                    it.erOppfyltOrdinærMedUtlededeFelter() -> VurderingStatus.OPPFYLT
                    it.erOppfyltForOrdinærEllerYrkesskadeSettBortIfraÅrsakssammenheng() ->
                        VurderingStatus.OPPFYLT_VED_ARSAKSSAMMENHENG
                    it.erIkkeOppfylt() -> VurderingStatus.IKKE_OPPFYLT
                    // § 11-5 er ikke oppfylt når brukeren skal vurderes for sykepengeerstatning (§ 11-13).
                    it.harNedsattArbeidsevne == ArbeidsevneNedsattValg.JA_FORBIGÅENDE_PROBLEMER ->
                        VurderingStatus.IKKE_OPPFYLT
                    // Student vurderes videre i eget steg.
                    else -> null
                },
                slåSammen(it.begrunnelse, it.yrkesskadeBegrunnelse),
                it.tilInnhold()
            )
        }

    private fun vedtakslengde(behandling: Behandling): List<Oppsummeringsvurdering> {
        val grunnlag = repositories.provide<VedtakslengdeRepository>().hentHvisEksisterer(behandling.id)
            ?: return emptyList()
        val rettighetsperiodeFom = repositories.provide<SakRepository>().hent(behandling.sakId).rettighetsperiode.fom
        if (visVedtakslengdeBeslutninger) return vedtakslengdeBeslutninger(grunnlag, rettighetsperiodeFom)
        // Samme periodeutledning som i vedtakslengdesteget: fom er forrige sluttdato + 1 dag.
        val perioder = grunnlag.gjeldendeVurderinger(rettighetsperiodeFom).segmenter()
            .associate { it.verdi.vurdertIBehandling to it.periode }
        return grunnlag.vurderinger.groupBy { it.vurdertIBehandling }.values.mapNotNull { vurderinger ->
            val vurdering = vurderinger.filter { it.vurdertManuelt }.maxByOrNull { it.opprettet }
                ?: vurderinger.maxByOrNull { it.opprettet }
                ?: return@mapNotNull null
            val sluttdato = vurdering.sluttdato.format(DateTimeFormatter.ofPattern("dd.MM.uuuu"))
            val fom = perioder[vurdering.vurdertIBehandling]?.fom
            Oppsummeringsvurdering(
                periode = fom?.let { Periode(minOf(it, vurdering.sluttdato), vurdering.sluttdato) },
                status = if (vurdering.vurdertManuelt) VurderingStatus.VEDTAKSPERIODE_MANUELL
                else VurderingStatus.VEDTAKSPERIODE_AUTOMATISK,
                begrunnelse = slåSammen("Vedtak til og med $sluttdato.", vurdering.begrunnelse),
                bruker = vurdering.vurdertAv,
                opprettet = vurdering.opprettet,
                vurdertIBehandling = vurdering.vurdertIBehandling,
                innhold = vurdering.tilInnhold()
            )
        }
    }

    private fun vedtakslengdeBeslutninger(
        grunnlag: VedtakslengdeGrunnlag,
        startdato: LocalDate
    ): List<Oppsummeringsvurdering> = grunnlag.historikk().map { endring ->
        val vurdering = endring.vurdering
        val sluttdato = vurdering.sluttdato.format(DateTimeFormatter.ofPattern("dd.MM.uuuu"))
        Oppsummeringsvurdering(
            // Null når sluttdatoen beholdes. Da har ikke vurderingen lagt til en periode.
            periode = endring.utvidelse(startdato),
            status = if (vurdering.vurdertManuelt) VurderingStatus.VEDTAKSPERIODE_MANUELL
            else VurderingStatus.VEDTAKSPERIODE_AUTOMATISK,
            begrunnelse = slåSammen("Vedtak til og med $sluttdato.", vurdering.begrunnelse),
            bruker = vurdering.vurdertAv,
            opprettet = vurdering.opprettet,
            vurdertIBehandling = vurdering.vurdertIBehandling,
            // Vedtakslengder erstatter ikke hverandre. Uten egen gruppe vises bare den siste uten periode.
            gruppe = vurdering.vurdertIBehandling,
            innhold = vurdering.tilInnhold()
                .copy(endring = endring.type, forrigeSluttdato = endring.forrigeSluttdato)
        )
    }
}

internal fun PeriodisertVurdering.tilOppsummering(
    status: VurderingStatus?,
    begrunnelse: String,
    innhold: VurderingInnhold? = null
): Oppsummeringsvurdering = Oppsummeringsvurdering(
    Periode(fom, tom ?: Tid.MAKS), status, begrunnelse, vurdertAv, opprettet, vurdertIBehandling,
    innhold = innhold
)
