package no.nav.aap.behandlingsflyt.repository

import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.beregning.BeregningsgrunnlagRepositoryImpl
import no.nav.aap.behandlingsflyt.faktagrunnlag.dokument.MottattDokumentRepositoryImpl
import no.nav.aap.behandlingsflyt.faktagrunnlag.dokument.dokumentinnhenting.KandidatForPåminnelseRepositoryImpl
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.medlemskap.MedlemskapUnntakForutgåendeRepositoryImpl
import no.nav.aap.behandlingsflyt.forretningsflyt.gjenopptak.GjenopptakRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.avklaringsbehov.AvklaringsbehovRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.behandling.BehandlingRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.behandling.brev.bestilling.BrevbestillingRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.behandling.mellomlagring.MellomlagretVurderingRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.behandling.oppfølgingsbehandling.OppfølgingsBehandlingRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.behandling.simulering.SimuleringRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.behandling.tilbakekrevingsbehandling.TilbakekrevingRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.behandling.tilkjentytelse.Reduksjon11_9RepositoryImpl
import no.nav.aap.behandlingsflyt.repository.behandling.tilkjentytelse.TilkjentYtelseRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.behandling.vedtak.VedtakRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.behandling.vedtak.samid.SamIdRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.behandling.vedtak.samvarsling.SamVarslingRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.InformasjonskravRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.aktivitetsplikt.Aktivitetsplikt11_7RepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.aktivitetsplikt.Aktivitetsplikt11_9RepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.barnetillegg.BarnetilleggRepositoryImpl
import no.nav.aap.meldeplikt.MeldeperiodeRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.delvurdering.rettighetstype.RettighetstypeRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.delvurdering.samordning.SamordningAndreStatligeYtelserRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.delvurdering.samordning.SamordningRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.delvurdering.samordning.GjenståendeSykedagerRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.delvurdering.samordning.SamordningUføreRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.delvurdering.samordning.SamordningYtelseRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.delvurdering.samordning.refusjonskrav.TjenestepensjonRefusjonskravVurderingRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.delvurdering.samordning.tjenestepensjon.TjenestePensjonRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.delvurdering.samordning.ytelsesvurdering.SamordningVurderingRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.delvurdering.stansopphør.StansOpphørRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.delvurdering.underveis.UnderveisRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.delvurdering.vilkårsresultat.VilkårsresultatRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.dokument.arbeid.MeldekortRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.klage.BehandlendeEnhetRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.klage.FormkravRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.klage.FullmektigRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.klage.KlagebehandlingKontorRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.klage.KlagebehandlingNayRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.klage.PåklagetBehandlingRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.klage.TrekkKlageRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.forutgåendemedlemskap.ForutgåendeMedlemskapRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.lovvalgmedlemskap.LovvalgMedlemskapRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.lovvalgmedlemskap.OppgittUtenlandsopplysningerRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.forutgåendemedlemskap.ForutgåendeDelvurderingRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.lovvalgmedlemskap.LovvalgDelvurderingRepositoryImpl
import no.nav.aap.overgangarbeid.OvergangArbeidRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.personopplysning.PersonopplysningForutgåendeRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.personopplysning.PersonopplysningRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.register.arena.ArenaMaksdatoRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.register.barn.BarnRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.register.dagpenger.DagpengerRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.register.inntekt.InntektGrunnlagRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.register.inntekt.ManuellInntektGrunnlagRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.register.institusjonsopphold.InstitusjonsoppholdRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.register.medlemsskap.MedlemskapUnntakRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.register.opphold.OppholdskravGrunnlagRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.register.tiltakspenger.TiltakspengerRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.register.uføre.UføreRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.register.uføre.UføreSøknadRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.register.yrkesskade.YrkesskadeRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.saksbehandler.andreYtelserOppgittISøknad.AndreYtelserOppgittISøknadRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.saksbehandler.arbeidsevne.ArbeidsevneRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.saksbehandler.arbeidsgiver.SamordningArbeidsgiverRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.saksbehandler.arbeidsopptrapping.ArbeidsopptrappingRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.saksbehandler.avbrytaktivitetspliktbehandling.AvbrytAktivitetspliktbehandlingRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.saksbehandler.avbrytrevurdering.AvbrytRevurderingRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.saksbehandler.avslag11_27.Avslag11_27RepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.saksbehandler.beregning.BeregningVurderingRepositoryImpl
import no.nav.aap.bistandsbehov.BistandRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.saksbehandler.etableringegenvirksomhet.EtableringEgenVirksomhetRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.saksbehandler.inntektsbortfall.InntektsbortfallRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.saksbehandler.krav.KravRepositoryImpl
import no.nav.aap.meldeplikt.MeldepliktRepositoryImpl
import no.nav.aap.meldeplikt.OverstyringMeldepliktRepositoryImpl
import no.nav.aap.utenlandsopphold.SøknadOmUtenlandsoppholdRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.saksbehandler.overganguføre.OvergangUføreRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.saksbehandler.refusjonkrav.RefusjonkravRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.saksbehandler.rettighetsperiode.VurderRettighetsperiodeRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.saksbehandler.samordning.BarnepensjonRepositoryImpl
import no.nav.aap.student.StudentRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.saksbehandler.student.SykestipendRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.saksbehandler.stønadsperiode.StønadsperiodeRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.saksbehandler.sykdom.SykdomRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.saksbehandler.sykdom.SykdomsvurderingForBrevRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.saksbehandler.sykdom.SykepengerErstatningRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.saksbehandler.sykepengerOgFerieOppgittISøknad.SykepengerOgFerieOppgittISøknadRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.saksbehandler.søknad.TrukketSøknadRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.saksbehandler.vedtakslengde.VedtakslengdeRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.svarfraanadreinstans.SvarFraAndreinstansRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.log.ContextRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.lås.TaSkriveLåsRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.pip.PipRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.sak.PersonRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.sak.SakRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.sak.ArenaMigreringRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.sak.ArenaMigreringsdataRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.test.TestAutomatiskMeldekortSakRepositoryImpl
import no.nav.aap.etterlevelse.sporing.SporingRepositoryImpl
import no.nav.aap.komponenter.repository.RepositoryRegistry
import no.nav.aap.motor.FlytJobbRepositoryImpl

val postgresRepositoryRegistry = RepositoryRegistry()
    .register<PersonRepositoryImpl>()
    .register<SakRepositoryImpl>()
    .register<ArenaMigreringRepositoryImpl>()
    .register<ArenaMigreringsdataRepositoryImpl>()
    .register<AvklaringsbehovRepositoryImpl>()
    .register<VilkårsresultatRepositoryImpl>()
    .register<PipRepositoryImpl>()
    .register<TaSkriveLåsRepositoryImpl>()
    .register<BeregningsgrunnlagRepositoryImpl>()
    .register<PersonopplysningRepositoryImpl>()
    .register<TilkjentYtelseRepositoryImpl>()
    .register<BrevbestillingRepositoryImpl>()
    .register<SamordningRepositoryImpl>()
    .register<MottattDokumentRepositoryImpl>()
    .register<MeldekortRepositoryImpl>()
    .register<UnderveisRepositoryImpl>()
    .register<ArbeidsevneRepositoryImpl>()
    .register<ArbeidsopptrappingRepositoryImpl>()
    .register<BarnetilleggRepositoryImpl>()
    .register<ContextRepositoryImpl>()
    .register<BistandRepositoryImpl>()
    .register<BeregningVurderingRepositoryImpl>()
    .register<SykdomRepositoryImpl>()
    .register<YrkesskadeRepositoryImpl>()
    .register<AndreYtelserOppgittISøknadRepositoryImpl>()
    .register<SykepengerOgFerieOppgittISøknadRepositoryImpl>()
    .register<UføreRepositoryImpl>()
    .register<UføreSøknadRepositoryImpl>()
    .register<LovvalgMedlemskapRepositoryImpl>()
    .register<OppgittUtenlandsopplysningerRepositoryImpl>()
    .register<SykepengerErstatningRepositoryImpl>()
    .register<SamordningVurderingRepositoryImpl>()
    .register<SamordningYtelseRepositoryImpl>()
    .register<GjenståendeSykedagerRepositoryImpl>()
    .register<SamordningUføreRepositoryImpl>()
    .register<SamordningAndreStatligeYtelserRepositoryImpl>()
    .register<SamordningArbeidsgiverRepositoryImpl>()
    .register<StudentRepositoryImpl>()
    .register<MeldepliktRepositoryImpl>()
    .register<SøknadOmUtenlandsoppholdRepositoryImpl>()
    .register<ForutgåendeMedlemskapRepositoryImpl>()
    .register<PersonopplysningForutgåendeRepositoryImpl>()
    .register<BarnRepositoryImpl>()
    .register<InstitusjonsoppholdRepositoryImpl>()
    .register<InntektGrunnlagRepositoryImpl>()
    .register<MeldeperiodeRepositoryImpl>()
    .register<VedtakRepositoryImpl>()
    .register<RefusjonkravRepositoryImpl>()
    .register<InformasjonskravRepositoryImpl>()
    .register<TjenestePensjonRepositoryImpl>()
    .register<TrukketSøknadRepositoryImpl>()
    .register<VurderRettighetsperiodeRepositoryImpl>()
    .register<FlytJobbRepositoryImpl>()
    .register<FormkravRepositoryImpl>()
    .register<PåklagetBehandlingRepositoryImpl>()
    .register<BehandlendeEnhetRepositoryImpl>()
    .register<MedlemskapUnntakRepositoryImpl>()
    .register<MedlemskapUnntakForutgåendeRepositoryImpl>()
    .register<TjenestepensjonRefusjonskravVurderingRepositoryImpl>()
    .register<BehandlingRepositoryImpl>()
    .register<SimuleringRepositoryImpl>()
    .register<KlagebehandlingKontorRepositoryImpl>()
    .register<KlagebehandlingNayRepositoryImpl>()
    .register<TrekkKlageRepositoryImpl>()
    .register<GjenopptakRepositoryImpl>()
    .register<ManuellInntektGrunnlagRepositoryImpl>()
    .register<SamIdRepositoryImpl>()
    .register<SamVarslingRepositoryImpl>()
    .register<SvarFraAndreinstansRepositoryImpl>()
    .register<FullmektigRepositoryImpl>()
    .register<OppfølgingsBehandlingRepositoryImpl>()
    .register<OverstyringMeldepliktRepositoryImpl>()
    .register<SykdomsvurderingForBrevRepositoryImpl>()
    .register<MellomlagretVurderingRepositoryImpl>()
    .register<Aktivitetsplikt11_7RepositoryImpl>()
    .register<OvergangUføreRepositoryImpl>()
    .register<OvergangArbeidRepositoryImpl>()
    .register<OppholdskravGrunnlagRepositoryImpl>()
    .register<AvbrytRevurderingRepositoryImpl>()
    .register<Aktivitetsplikt11_9RepositoryImpl>()
    .register<Reduksjon11_9RepositoryImpl>()
    .register<TilbakekrevingRepositoryImpl>()
    .register<InntektsbortfallRepositoryImpl>()
    .register<SykestipendRepositoryImpl>()
    .register<BarnepensjonRepositoryImpl>()
    .register<VedtakslengdeRepositoryImpl>()
    .register<DagpengerRepositoryImpl>()
    .register<TiltakspengerRepositoryImpl>()
    .register<RettighetstypeRepositoryImpl>()
    .register<EtableringEgenVirksomhetRepositoryImpl>()
    .register<StansOpphørRepositoryImpl>()
    .register<AvbrytAktivitetspliktbehandlingRepositoryImpl>()
    .register<KravRepositoryImpl>()
    .register<TestAutomatiskMeldekortSakRepositoryImpl>()
    .register<Avslag11_27RepositoryImpl>()
    .register<StønadsperiodeRepositoryImpl>()
    .register<ArenaMaksdatoRepositoryImpl>()
    .register<KandidatForPåminnelseRepositoryImpl>()
    .register<LovvalgDelvurderingRepositoryImpl>()
    .register<ForutgåendeDelvurderingRepositoryImpl>()
    .register<SporingRepositoryImpl>()
