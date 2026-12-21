package no.nav.aap.behandlingsflyt.behandling.vilkaarsoppsummering

import no.nav.aap.behandlingsflyt.behandling.beregning.Beregning
import no.nav.aap.behandlingsflyt.behandling.beregning.BeregningService
import no.nav.aap.behandlingsflyt.behandling.vilkår.inntektsbortfall.InntektsbortfallKanBehandlesAutomatisk
import no.nav.aap.behandlingsflyt.behandling.vilkår.inntektsbortfall.InntektsbortfallVurderingService
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.inntekt.InntektGrunnlagRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.personopplysninger.PersonopplysningRepository
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.SakRepository
import no.nav.aap.barnetillegg.BarnRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt.Aktivitetsplikt11_7Repository
import no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt.Aktivitetsplikt11_9Repository
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.yrkesskade.YrkesskadeRepository
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.AvklaringsbehovRepository
import no.nav.aap.behandlingsflyt.behandling.avslag11_27.Avslag11_27Repository
import no.nav.aap.behandlingsflyt.behandling.inntektsbortfall.InntektsbortfallRepository
import no.nav.aap.behandlingsflyt.behandling.institusjonsopphold.giReduksjon
import no.nav.aap.behandlingsflyt.behandling.rettighetsperiode.VurderRettighetsperiodeRepository
import no.nav.aap.behandlingsflyt.behandling.samordning.AvklaringsType
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.andrestatligeytelservurdering.SamordningAndreStatligeYtelserRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.arbeidsgiver.SamordningArbeidsgiverRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.uførevurdering.SamordningUføreRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.ytelsevurdering.SamordningVurderingRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.formkrav.FormkravRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.klagebehandling.kontor.KlagebehandlingKontorRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.klagebehandling.nay.KlagebehandlingNayRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.inntekt.ManuellInntektGrunnlagRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.institusjonsopphold.InstitusjonsoppholdRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.beregning.BeregningVurderingRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.RelevantSøknadKrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.samordning.barnepensjon.BarnepensjonRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.samordning.refusjonskrav.TjenestepensjonRefusjonsKravVurderingRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.student.sykestipend.SykestipendRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.tjenestepensjon.TjenestePensjonRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.stønadsperiode.RelevantKravType
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.stønadsperiode.StønadsperiodeRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.SykdomRepository
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Status
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.Behandling
import no.nav.aap.komponenter.repository.RepositoryProvider
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Tid
import no.nav.aap.meldeplikt.MeldepliktOverstyringStatus
import no.nav.aap.meldeplikt.OverstyringMeldepliktRepository

internal class ØvrigeVilkårsvurderinger(private val repositories: RepositoryProvider) {
    private fun inntektsbortfallGrunnlag(behandling: Behandling): InntektsbortfallKanBehandlesAutomatisk? {
        val id = behandling.id
        val fødselsdato = repositories.provide<PersonopplysningRepository>()
            .hentBrukerPersonOpplysningHvisEksisterer(id)?.fødselsdato ?: return null
        val inntekter = Beregning.kombinerInntektOgManuellInntekt(
            repositories.provide<InntektGrunnlagRepository>().hentHvisEksisterer(id)?.inntekter.orEmpty(),
            repositories.provide<ManuellInntektGrunnlagRepository>().hentHvisEksisterer(id)?.manuelleInntekter.orEmpty()
        )
        return InntektsbortfallVurderingService(
            BeregningService(repositories).utledRelevanteBeregningsÅr(id),
            repositories.provide<SakRepository>().hent(behandling.sakId).rettighetsperiode
        ).vurderInntektsbortfall(fødselsdato, inntekter)
    }

    @Suppress("DEPRECATION")
    fun hent(definisjon: Definisjon, behandling: Behandling): List<Oppsummeringsvurdering> {
        val id = behandling.id
        return when (definisjon) {
            Definisjon.AVKLAR_YRKESSKADE ->
                listOfNotNull(repositories.provide<SykdomRepository>().hentHvisEksisterer(id)?.yrkesskadevurdering)
                    .map {
                        val grunnlag = repositories.provide<YrkesskadeRepository>().hentHvisEksisterer(id)
                        Oppsummeringsvurdering(
                            null, null, it.begrunnelse, it.vurdertAv,
                            it.vurdertTidspunkt?.tilInstant(),
                            innhold = it.tilInnhold(grunnlag?.yrkesskader, grunnlag?.oppgittYrkesskadeISøknad)
                        )
                    }

            Definisjon.FASTSETT_BEREGNINGSTIDSPUNKT ->
                listOfNotNull(
                    repositories.provide<BeregningVurderingRepository>().hentHvisEksisterer(id)?.tidspunktVurdering
                )
                    .map {
                        Oppsummeringsvurdering(
                            null, null, slåSammen(it.begrunnelse, it.ytterligereNedsattBegrunnelse),
                            it.vurdertAv, it.vurdertTidspunkt?.tilInstant(), innhold = it.tilInnhold()
                        )
                    }

            Definisjon.FASTSETT_YRKESSKADEINNTEKT -> {
                val registrerte = repositories.provide<YrkesskadeRepository>().hentHvisEksisterer(id)?.yrkesskader
                repositories.provide<BeregningVurderingRepository>().hentHvisEksisterer(id)
                    ?.yrkesskadeBeløpVurdering?.vurderinger.orEmpty().map {
                        Oppsummeringsvurdering(
                            null, null, it.begrunnelse, it.vurdertAv, it.vurdertTidspunkt?.tilInstant(),
                            gruppe = it.referanse, innhold = it.tilInnhold(registrerte)
                        )
                    }
            }

            Definisjon.FASTSETT_MANUELL_INNTEKT ->
                repositories.provide<ManuellInntektGrunnlagRepository>().hentHvisEksisterer(id)
                    ?.manuelleInntekter.orEmpty().map {
                        Oppsummeringsvurdering(
                            it.månedsPeriode ?: Periode(it.år.atDay(1), it.år.atMonth(12).atEndOfMonth()),
                            null, it.begrunnelse, it.vurdertAv, it.opprettet.tilInstant(),
                            gruppe = it.år, innhold = it.tilInnhold()
                        )
                    }

            Definisjon.VURDER_INNTEKTSBORTFALL ->
                listOfNotNull(repositories.provide<InntektsbortfallRepository>().hentHvisEksisterer(id)).map {
                    Oppsummeringsvurdering(
                        null, null, it.begrunnelse, it.vurdertAv,
                        it.opprettetTid.tilInstant(), it.vurdertIBehandling, innhold = it.tilInnhold(inntektsbortfallGrunnlag(behandling))
                    )
                }

            Definisjon.VURDER_AVSLAG_11_27,
            Definisjon.VURDER_KRAV,
            Definisjon.AVKLAR_STØNADSPERIODE,
            Definisjon.VURDER_RETTIGHETSPERIODE,
            Definisjon.OVERSTYR_IKKE_OPPFYLT_MELDEPLIKT -> kravOgAktivitetsplikt(definisjon, behandling)

            else -> øvrigeVilkår(definisjon, behandling)
        }
    }

    @Suppress("DEPRECATION")
    private fun kravOgAktivitetsplikt(
        definisjon: Definisjon,
        behandling: Behandling
    ): List<Oppsummeringsvurdering> {
        val id = behandling.id
        return when (definisjon) {
            Definisjon.VURDER_AVSLAG_11_27 -> {
                val krav = repositories.provide<KravRepository>().hentHvisEksisterer(id)
                val vurderinger = repositories.provide<Avslag11_27Repository>().hentHvisEksisterer(id)
                val perioder = krav?.kravtidslinje()?.segmenter()
                    ?.associate { it.verdi.referanse to it.periode }.orEmpty()
                val relevanteKrav = krav?.gjeldendeRelevanteKravInkludertMigrerteKrav().orEmpty().associateBy { it.referanse }
                vurderinger?.gjeldendeVurderinger().orEmpty().map {
                    Oppsummeringsvurdering(
                        perioder[it.referanse], it.skalAvslås1127?.let { avslag -> oppfylt(!avslag) },
                        it.begrunnelse, it.vurdertAv, it.opprettet, it.vurdertIBehandling, it.referanse,
                        innhold = it.tilInnhold(relevanteKrav[it.referanse])
                    )
                }
            }

            Definisjon.VURDER_KRAV ->
                repositories.provide<KravRepository>().hentHvisEksisterer(id)?.gjeldendeVurderinger().orEmpty().map {
                    val begrunnelse = if (it is RelevantSøknadKrav) {
                        slåSammen(it.begrunnelse, it.søknadsdato.begrunnelse, it.overstyrMuligRettFra?.begrunnelse)
                    } else it.begrunnelse
                    Oppsummeringsvurdering(
                        null, null, begrunnelse, it.vurdertAv, it.opprettet, it.vurdertIBehandling, it.referanse
                    )
                }

            Definisjon.AVKLAR_STØNADSPERIODE ->
                repositories.provide<StønadsperiodeRepository>().hentHvisEksisterer(id)
                    ?.gjeldendeVurderinger().orEmpty().map {
                        Oppsummeringsvurdering(
                            Periode(it.startDato, Tid.MAKS), oppfylt(it.relevantKravType != RelevantKravType.AVSLAG),
                            it.begrunnelse, it.vurdertAv, it.opprettet, it.vurdertIBehandling, it.referanse
                        )
                    }

            Definisjon.VURDER_RETTIGHETSPERIODE ->
                listOfNotNull(repositories.provide<VurderRettighetsperiodeRepository>().hentVurdering(id)).map {
                    Oppsummeringsvurdering(
                        null, oppfylt(it.harRettUtoverSøknadsdato.harOverstyrt()), it.begrunnelse,
                        it.vurdertAv, it.vurdertDato.tilInstant()
                    )
                }

            Definisjon.OVERSTYR_IKKE_OPPFYLT_MELDEPLIKT ->
                repositories.provide<OverstyringMeldepliktRepository>().hentHvisEksisterer(id)
                    ?.vurderinger.orEmpty().flatMap { vurdering ->
                        vurdering.perioder.map {
                            Oppsummeringsvurdering(
                                Periode(it.fom, it.tom),
                                oppfylt(it.meldepliktOverstyringStatus != MeldepliktOverstyringStatus.IKKE_MELDT_SEG),
                                it.begrunnelse, vurdering.vurdertAv, vurdering.opprettetTid?.tilInstant(),
                                vurdertIBehandling =
                                    if (vurdering.vurdertIBehandling == behandling.referanse) id else null,
                                innhold = it.tilInnhold()
                            )
                        }
                    }

            else -> error("[Utviklerfeil] Uventet krav eller aktivitetsplikt ${definisjon.kode}")
        }
    }

    private fun øvrigeVilkår(definisjon: Definisjon, behandling: Behandling): List<Oppsummeringsvurdering> {
        val id = behandling.id
        return when (definisjon) {
            Definisjon.AVKLAR_HELSEINSTITUSJON ->
                repositories.provide<InstitusjonsoppholdRepository>().hentHvisEksisterer(id)
                    ?.let { grunnlag ->
                        val oppholdsgrupper = grunnlag.helseoppholdsgrupper()
                        grunnlag.helseoppholdvurderinger?.vurderinger.orEmpty().map {
                            Oppsummeringsvurdering(
                                it.periode,
                                when {
                                    it.erHistoriskUtenReduksjonsberegning ->
                                        VurderingStatus.HISTORISK_UTEN_REDUKSJONSBEREGNING
                                    it.giReduksjon() -> VurderingStatus.REDUKSJON
                                    else -> VurderingStatus.IKKE_REDUKSJON
                                },
                                it.begrunnelse, it.vurdertAv, it.vurdertTidspunkt?.tilInstant(), it.vurdertIBehandling,
                                innhold = it.tilInnhold(oppholdsgrupper)
                            )
                        }
                    }.orEmpty()

            Definisjon.AVKLAR_SONINGSFORRHOLD ->
                repositories.provide<InstitusjonsoppholdRepository>().hentHvisEksisterer(id)
                    ?.soningsVurderinger?.let { grunnlag ->
                        // fraDato skiller ellers like vurderinger, så vi komprimerer på innholdet
                        grunnlag.tilTidslinje().mapValue { it.tilInnhold() }.komprimer().segmenter().map {
                            Oppsummeringsvurdering(
                                it.periode, if (it.verdi.skalOpphøre) VurderingStatus.STANS else VurderingStatus.IKKE_STANS,
                                it.verdi.begrunnelse,
                                grunnlag.vurdertAv, grunnlag.vurdertTidspunkt.tilInstant(), innhold = it.verdi,
                                felleSignatur = true
                            )
                        }
                    }.orEmpty()

            Definisjon.AVKLAR_BARNETILLEGG ->
                repositories.provide<BarnRepository>().let { barnRepository ->
                    val registerbarn = barnRepository.hentHvisEksisterer(id)?.registerbarn?.barn.orEmpty()
                    barnRepository.hentVurderteBarnHvisEksisterer(id)?.let { vurderte -> vurderte to registerbarn }
                }?.let { (vurderte, registerbarn) ->
                    vurderte.barn.flatMap { barn ->
                        barn.tilTidslinje().segmenter().map {
                            Oppsummeringsvurdering(
                                it.periode, oppfylt(it.verdi.harForeldreAnsvar), it.verdi.begrunnelse,
                                vurderte.vurdertAv, vurderte.vurdertTidspunkt.tilInstant(),
                                gruppe = barn.ident.hentIdent() ?: barn.ident,
                                innhold = it.verdi.tilInnhold(barn.ident, registerbarn.any { rb -> rb.ident.er(barn.ident) }),
                                felleSignatur = true
                            )
                        }
                    }
                }.orEmpty()

            Definisjon.AVKLAR_SAMORDNING_GRADERING,
            Definisjon.AVKLAR_SAMORDNING_UFØRE,
            Definisjon.SAMORDNING_ANDRE_STATLIGE_YTELSER,
            Definisjon.SAMORDNING_ARBEIDSGIVER,
            Definisjon.SAMORDNING_BARNEPENSJON,
            Definisjon.AVKLAR_SAMORDNING_SYKESTIPEND,
            Definisjon.SAMORDNING_REFUSJONS_KRAV -> samordning(definisjon, behandling)

            Definisjon.VURDER_FORMKRAV ->
                listOfNotNull(repositories.provide<FormkravRepository>().hentHvisEksisterer(id)?.vurdering).map {
                    Oppsummeringsvurdering(
                        null, oppfylt(it.erOppfylt()), it.begrunnelse, it.vurdertAv, it.opprettet,
                        innhold = it.tilInnhold()
                    )
                }

            Definisjon.VURDER_KLAGE_KONTOR ->
                listOfNotNull(repositories.provide<KlagebehandlingKontorRepository>().hentHvisEksisterer(id)?.vurdering)
                    .map {
                        Oppsummeringsvurdering(
                            null, null, slåSammen(it.begrunnelse, it.notat), it.vurdertAv, it.opprettet,
                            innhold = it.tilInnhold()
                        )
                    }

            Definisjon.VURDER_KLAGE_NAY ->
                listOfNotNull(repositories.provide<KlagebehandlingNayRepository>().hentHvisEksisterer(id)?.vurdering)
                    .map {
                        Oppsummeringsvurdering(
                            null, null, slåSammen(it.begrunnelse, it.notat), it.vurdertAv, it.opprettet,
                            innhold = it.tilInnhold()
                        )
                    }

            Definisjon.VURDER_BRUDD_11_7, Definisjon.VURDER_BRUDD_11_9 -> aktivitetsplikt(definisjon, id)

            else -> error("[Utviklerfeil] Mangler oppsummering for avklaringsbehov ${definisjon.kode}")
        }
    }

    private fun aktivitetsplikt(definisjon: Definisjon, id: BehandlingId): List<Oppsummeringsvurdering> =
        when (definisjon) {
            // Vurderingen gjelder fra og med fom og til neste vurdering tar over.
            Definisjon.VURDER_BRUDD_11_7 ->
                repositories.provide<Aktivitetsplikt11_7Repository>().hentHvisEksisterer(id)?.vurderinger.orEmpty()
                    .map {
                        Oppsummeringsvurdering(
                            Periode(it.fom, Tid.MAKS), oppfylt(it.erOppfylt), it.begrunnelse, it.vurdertAv,
                            it.opprettet, it.vurdertIBehandling, innhold = it.tilInnhold()
                        )
                    }

            // Hvert brudd gjelder én dato og vurderes uavhengig av de andre.
            Definisjon.VURDER_BRUDD_11_9 ->
                repositories.provide<Aktivitetsplikt11_9Repository>().hentHvisEksisterer(id)?.vurderinger.orEmpty()
                    .map {
                        Oppsummeringsvurdering(
                            Periode(it.dato, it.dato), null, it.begrunnelse, it.vurdertAv, it.opprettet,
                            it.vurdertIBehandling, innhold = it.tilInnhold()
                        )
                    }

            else -> error("[Utviklerfeil] Uventet aktivitetsplikt ${definisjon.kode}")
        }

    private fun samordning(definisjon: Definisjon, behandling: Behandling): List<Oppsummeringsvurdering> {
        val id = behandling.id
        return when (definisjon) {
            Definisjon.AVKLAR_SAMORDNING_GRADERING ->
                repositories.provide<SamordningVurderingRepository>().hentHvisEksisterer(id)?.let { grunnlag ->
                    val ytelser = grunnlag.vurderinger.filter { it.ytelseType.type == AvklaringsType.MANUELL }
                        .flatMap { ytelse -> ytelse.vurderingPerioder.map { ytelse.ytelseType to it } }
                        .sortedBy { (_, periode) -> periode.periode.fom }
                    // Alle ytelsene vises sammen i én vurdering uten periode og status, som i vurderingssteget.
                    listOf(
                        Oppsummeringsvurdering(
                            null,
                            null, grunnlag.begrunnelse.orEmpty(), grunnlag.vurdertAv,
                            grunnlag.vurdertTidspunkt.tilInstant(),
                            innhold = SamordningGraderingInnhold(
                                grunnlag.begrunnelse.orEmpty(),
                                ytelser.map { (type, it) ->
                                    SamordningGraderingYtelseInnhold(
                                        type, it.periode.fom, it.periode.tom,
                                        it.gradering?.prosentverdi(), it.kronesum?.toDouble()
                                    )
                                })
                        )
                    )
                }.orEmpty()

            Definisjon.AVKLAR_SAMORDNING_UFØRE ->
                repositories.provide<SamordningUføreRepository>().hentHvisEksisterer(id)?.vurdering?.let { v ->
                    // Alle periodene vises sammen i én vurdering uten periode og status, som i vurderingssteget.
                    listOf(
                        Oppsummeringsvurdering(
                            null, null, v.begrunnelse, v.vurdertAv, v.vurdertTidspunkt?.tilInstant(),
                            innhold = SamordningUføreInnhold(
                                v.begrunnelse,
                                v.vurderingPerioder.sortedBy { it.virkningstidspunkt }.map {
                                    SamordningUførePeriodeInnhold(
                                        it.virkningstidspunkt, it.uføregradTilSamordning.prosentverdi()
                                    )
                                })
                        )
                    )
                }.orEmpty()

            Definisjon.SAMORDNING_ARBEIDSGIVER ->
                repositories.provide<SamordningArbeidsgiverRepository>().hentHvisEksisterer(id)?.vurdering?.let { v ->
                    listOf(
                        Oppsummeringsvurdering(
                            null, null, v.begrunnelse, v.vurdertAv, v.vurdertTidspunkt?.tilInstant(),
                            innhold = SamordningArbeidsgiverInnhold(
                                v.begrunnelse,
                                v.perioder.sortedBy { it.fom }.map { ArbeidsgiverPeriodeInnhold(it.fom, it.tom) })
                        )
                    )
                }.orEmpty()

            else -> øvrigSamordning(definisjon, behandling)
        }
    }

    private fun øvrigSamordning(definisjon: Definisjon, behandling: Behandling): List<Oppsummeringsvurdering> {
        val id = behandling.id
        return when (definisjon) {
            Definisjon.SAMORDNING_ANDRE_STATLIGE_YTELSER ->
                repositories.provide<SamordningAndreStatligeYtelserRepository>().hentHvisEksisterer(id)
                    ?.vurdering?.let { v ->
                        val perioder = v.vurderingPerioder.sortedBy { it.periode.fom }
                        // Alle ytelsene vises sammen i én vurdering uten periode, som i vurderingssteget.
                        listOf(
                            Oppsummeringsvurdering(
                                null,
                                null,
                                v.begrunnelse, v.vurdertAv, v.vurdertTidspunkt.tilInstant(),
                                innhold = AndreStatligeYtelserInnhold(
                                    v.begrunnelse,
                                    perioder.map {
                                        AndreStatligeYtelserPeriodeInnhold(it.ytelse, it.periode.fom, it.periode.tom)
                                    })
                            )
                        )
                    }.orEmpty()

            Definisjon.SAMORDNING_BARNEPENSJON ->
                repositories.provide<BarnepensjonRepository>().hentHvisEksisterer(id)?.vurdering?.let { v ->
                    listOf(
                        Oppsummeringsvurdering(
                            null, null, v.begrunnelse, v.vurdertAv, v.opprettet, v.vurdertIBehandling,
                            innhold = BarnepensjonInnhold(
                                v.begrunnelse,
                                v.perioder.sortedBy { it.fom }.map {
                                    BarnepensjonPeriodeInnhold(
                                        it.periode.fom, it.tom?.atEndOfMonth(), it.månedsats.verdi.toDouble()
                                    )
                                })
                        )
                    )
                }.orEmpty()

            Definisjon.AVKLAR_SAMORDNING_SYKESTIPEND ->
                repositories.provide<SykestipendRepository>().hentHvisEksisterer(id)?.vurdering?.let { v ->
                    // Alle periodene vises sammen i én vurdering uten periode og status, som i vurderingssteget.
                    listOf(
                        Oppsummeringsvurdering(
                            null, null, v.begrunnelse, v.vurdertAv, v.opprettet, v.vurdertIBehandling,
                            innhold = SykestipendInnhold(
                                v.begrunnelse,
                                v.perioder.sortedBy { it.fom }.map { SykestipendPeriodeInnhold(it.fom, it.tom) })
                        )
                    )
                }.orEmpty()

            Definisjon.SAMORDNING_REFUSJONS_KRAV ->
                listOfNotNull(repositories.provide<TjenestepensjonRefusjonsKravVurderingRepository>()
                    .hentHvisEksisterer(id)).map { v ->
                    val løst = repositories.provide<AvklaringsbehovRepository>().hentAvklaringsbehovene(id)
                        .hentBehovForDefinisjon(definisjon)?.aktivHistorikk
                        ?.filter { it.status == Status.AVSLUTTET && it.endretAv.erNavIdent() }
                        ?.maxByOrNull { it.tidsstempel }
                    val ytelser = repositories.provide<TjenestePensjonRepository>().hentHvisEksisterer(id).orEmpty()
                        .flatMap { forhold ->
                            forhold.ytelser.map {
                                TjenestepensjonYtelseInnhold(
                                    it.ytelseIverksattFom, it.ytelseIverksattTom, forhold.ordning.navn, it.ytelseType
                                )
                            }
                        }.sortedBy { it.fom }
                    Oppsummeringsvurdering(
                        v.fom?.let { Periode(it, v.tom ?: Tid.MAKS) }, null, v.begrunnelse,
                        løst?.endretAv, løst?.tidsstempel?.tilInstant(),
                        innhold = RefusjonskravInnhold(v.begrunnelse, v.harKrav, ytelser)
                    )
                }

            else -> error("[Utviklerfeil] Uventet samordning ${definisjon.kode}")
        }
    }
}
