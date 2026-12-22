package no.nav.aap.behandlingsflyt.behandling.brev

import no.nav.aap.behandlingsflyt.SYSTEMBRUKER
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.AvklaringsbehovRepository
import no.nav.aap.behandlingsflyt.behandling.brev.bestilling.TypeBrev
import no.nav.aap.behandlingsflyt.behandling.tilkjentytelse.GraderingGrunnlag
import no.nav.aap.behandlingsflyt.behandling.tilkjentytelse.MINSTE_ÅRLIG_YTELSE_TIDSLINJE
import no.nav.aap.behandlingsflyt.behandling.tilkjentytelse.Minstesats
import no.nav.aap.behandlingsflyt.behandling.tilkjentytelse.Tilkjent
import no.nav.aap.behandlingsflyt.behandling.tilkjentytelse.TilkjentYtelseRepository
import no.nav.aap.behandlingsflyt.behandling.vedtak.VedtakRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.Faktagrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt.Aktivitetsplikt11_7Repository
import no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt.Aktivitetsplikt11_7Vurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.beregning.BeregningsgrunnlagRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.beregning.Grunnlag11_19
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.beregning.GrunnlagInntekt
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.tjenestepensjon.TjenestePensjonForhold
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.tjenestepensjon.TjenestePensjonOrdning
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.tjenestepensjon.TjenestePensjonRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.tjenestepensjon.TjenestePensjonYtelse
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.tjenestepensjon.YtelseTypeCode
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.stansopphør.GjeldendeStansEllerOpphør
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.stansopphør.StansEllerOpphør
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.stansopphør.StansOpphørGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.stansopphør.StansOpphørRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.underveis.ArbeidsGradering
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.underveis.UnderveisGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.underveis.UnderveisRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.underveis.Underveisperiode
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.underveis.UnderveisÅrsak
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Avslagsårsak
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.RettighetsType
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Utfall
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Vilkår
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Vilkårsperiode
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Vilkårsresultat
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.VilkårsresultatRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Vilkårtype
import no.nav.aap.behandlingsflyt.faktagrunnlag.dokument.MottattDokument
import no.nav.aap.behandlingsflyt.faktagrunnlag.dokument.MottattDokumentRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.dokument.StrukturertDokument
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.Hjemmel
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.behandlendeenhet.BehandlendeEnhetRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.behandlendeenhet.BehandlendeEnhetVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.formkrav.FormkravRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.formkrav.FormkravVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.klagebehandling.KlageInnstilling
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.klagebehandling.kontor.KlagebehandlingKontorRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.klagebehandling.kontor.KlagevurderingKontor
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.klagebehandling.nay.KlagebehandlingNayRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.klagebehandling.nay.KlagevurderingNay
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.påklagetbehandling.PåklagetBehandlingRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.påklagetbehandling.PåklagetBehandlingVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.påklagetbehandling.PåklagetVedtakType
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.inntekt.Grunnbeløp
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.personopplysninger.Dødsdato
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.personopplysninger.Fødselsdato
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.personopplysninger.PersonStatus
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.personopplysninger.Personopplysning
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.personopplysninger.PersonopplysningRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.arbeidsopptrapping.ArbeidsopptrappingRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.arbeidsopptrapping.ArbeidsopptrappingVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.beregning.BeregningVurderingRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.beregning.BeregningstidspunktVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.overgangufore.OvergangUføreRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.overgangufore.OvergangUføreVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.overgangufore.UføreSøknadVedtakResultat
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.refusjonkrav.RefusjonkravRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.refusjonkrav.RefusjonkravVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.samordning.refusjonskrav.TjenestepensjonRefusjonsKravVurderingRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.samordning.refusjonskrav.TjenestepensjonRefusjonskravVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.ArbeidsevneNedsattValg
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.SykdomRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.Sykdomsvurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.Yrkesskadevurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdomsvurderingbrev.SykdomsvurderingForBrev
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdomsvurderingbrev.SykdomsvurderingForBrevRepository
import no.nav.aap.behandlingsflyt.integrasjon.createGatewayProvider
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.kontrakt.behandling.Status
import no.nav.aap.behandlingsflyt.kontrakt.behandling.TypeBehandling
import no.nav.aap.behandlingsflyt.kontrakt.hendelse.InnsendingReferanse
import no.nav.aap.behandlingsflyt.kontrakt.hendelse.InnsendingType
import no.nav.aap.behandlingsflyt.kontrakt.hendelse.dokumenter.KlageV0
import no.nav.aap.behandlingsflyt.kontrakt.steg.StegType
import no.nav.aap.behandlingsflyt.sakogbehandling.Ident
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.Behandling
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingRepository
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.StegTilstand
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.VurderingsbehovMedPeriode
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.VurderingsbehovOgÅrsak
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.ÅrsakTilOpprettelse
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.Vurderingsbehov
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.StegStatus
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.PersoninfoBulkGateway
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.SakId
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.SakRepository
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.adapters.Personinfo
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.db.PersonRepository
import no.nav.aap.behandlingsflyt.test.FakeUnleashBaseWithDefaultDisabled
import no.nav.aap.behandlingsflyt.test.april
import no.nav.aap.behandlingsflyt.test.august
import no.nav.aap.behandlingsflyt.test.desember
import no.nav.aap.behandlingsflyt.test.februar
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.inMemoryRepositoryProvider
import no.nav.aap.behandlingsflyt.test.januar
import no.nav.aap.behandlingsflyt.test.juli
import no.nav.aap.behandlingsflyt.test.juni
import no.nav.aap.behandlingsflyt.test.mars
import no.nav.aap.behandlingsflyt.test.mai
import no.nav.aap.behandlingsflyt.test.november
import no.nav.aap.behandlingsflyt.test.oktober
import no.nav.aap.behandlingsflyt.test.september
import no.nav.aap.behandlingsflyt.unleash.BehandlingsflytFeature
import no.nav.aap.komponenter.tidslinje.Tidslinje
import no.nav.aap.komponenter.tidslinje.tidslinjeOf
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Beløp
import no.nav.aap.komponenter.verdityper.Bruker
import no.nav.aap.komponenter.verdityper.Dagsatser
import no.nav.aap.komponenter.verdityper.GUnit
import no.nav.aap.komponenter.verdityper.Prosent
import no.nav.aap.komponenter.verdityper.TimerArbeid
import no.nav.aap.verdityper.dokument.Kanal
import no.nav.aap.student.StudentRepository
import no.nav.aap.student.StudentVurdering
import no.nav.aap.verdityper.dokument.JournalpostId
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Disabled
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertNull
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.util.ReadsSystemProperty
import org.junit.jupiter.api.util.RestoreSystemProperties
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.EnumSource
import org.junit.jupiter.params.provider.MethodSource
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Year
import java.time.temporal.ChronoUnit
import java.util.UUID
import java.util.stream.Stream
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull

@ReadsSystemProperty
class BrevUtlederServiceTest {
    val repositoryProvider = inMemoryRepositoryProvider
    val gatewayProvider = createGatewayProvider {
        register<BrevUtlederServiceTestUnleash>()
        register<TestPersoninfoBulkGateway>()
    }

    val tilkjentYtelseRepository = repositoryProvider.provide<TilkjentYtelseRepository>()
    val vedtakRepository = repositoryProvider.provide<VedtakRepository>()
    val behandlingRepository = repositoryProvider.provide<BehandlingRepository>()
    val beregningsgrunnlagRepository = repositoryProvider.provide<BeregningsgrunnlagRepository>()
    val beregningVurderingRepository = repositoryProvider.provide<BeregningVurderingRepository>()
    val aktivitetspliktRepository = repositoryProvider.provide<Aktivitetsplikt11_7Repository>()
    val arbeidsopptrappingRepository = repositoryProvider.provide<ArbeidsopptrappingRepository>()
    val sykdomsvurderingForBrevRepository = repositoryProvider.provide<SykdomsvurderingForBrevRepository>()
    val sykdomRepository = repositoryProvider.provide<SykdomRepository>()
    val underveisRepository = repositoryProvider.provide<UnderveisRepository>()
    val overgangUføreRepository = repositoryProvider.provide<OvergangUføreRepository>()
    val unleashGateway = BrevUtlederServiceTestUnleash
    val stansOpphørRepository = repositoryProvider.provide<StansOpphørRepository>()
    val tpRefusjonskravRepository = repositoryProvider.provide<TjenestepensjonRefusjonsKravVurderingRepository>()
    val tjenestePensjonRepository = repositoryProvider.provide<TjenestePensjonRepository>()
    val refusjonkravRepository = repositoryProvider.provide<RefusjonkravRepository>()
    private val rettighetsperiode = Periode(1 januar 2025, 31 desember 2025)
    val brevUtlederService = BrevUtlederService(
        repositoryProvider,
        gatewayProvider
    )
    val brevUtlederServiceMedAutomatiskStans1118 = BrevUtlederService(
        repositoryProvider,
        gatewayProvider
    )

    val virkningstidspunkt = 1 januar 2025

    @Nested
    inner class Dødsfallsbrev {
        @Test
        fun `velger vanlig endringsbrev ved manuell dødsfallsrevurdering uten dødsdato`() {
            val revurdering = gittManuellDødsfallsrevurdering(dødsdato = null)

            val brevbehov = brevUtlederService.utledBehovForMeldingOmVedtak(revurdering.id, rettighetsperiode)

            assertEquals(VedtakEndring, brevbehov)
        }

        @Test
        fun `velger dødsfallsbrev med lagret dødsdato ved manuell dødsfallsrevurdering`() {
            val dødsdato = 15 januar 2025
            val revurdering = gittManuellDødsfallsrevurdering(Dødsdato(dødsdato))

            val brevbehov = brevUtlederService.utledBehovForMeldingOmVedtak(revurdering.id, rettighetsperiode)

            assertEquals(VedtakEndringDødsfall(dødsdato, "Test Person"), brevbehov)
        }

        private fun gittManuellDødsfallsrevurdering(dødsdato: Dødsdato?): Behandling {
            val person = repositoryProvider.provide<PersonRepository>().finnEllerOpprett(listOf(Ident("12345678910")))
            val sak = repositoryProvider.provide<SakRepository>().finnEllerOpprett(person, virkningstidspunkt)
            val forrigeBehandling = gittBehandling(sakId = sak.id, status = Status.AVSLUTTET)
            val revurdering = gittBehandling(
                typeBehandling = TypeBehandling.Revurdering,
                forrigeBehandlingId = forrigeBehandling.id,
                sakId = sak.id,
                årsakTilOpprettelse = ÅrsakTilOpprettelse.MANUELL_OPPRETTELSE,
                vurderingsbehov = listOf(Vurderingsbehov.DØDSFALL_BRUKER)
            )
            repositoryProvider.provide<PersonopplysningRepository>().lagre(
                revurdering.id,
                Personopplysning(
                    fødselsdato = Fødselsdato(1 januar 1980),
                    dødsdato = dødsdato,
                    status = if (dødsdato == null) PersonStatus.bosatt else PersonStatus.doed,
                    statsborgerskap = emptyList()
                )
            )
            return revurdering
        }
    }

    @Nested
    inner class TestGruppe_UtvidVedtakslengde {

        @Test
        fun `utledBehov legger ved sisteDagMedYtelse & fomDato i faktagrunnlag for UtvidVedtakslengde brev ved revurdering`() {
            val sisteDagFørstegang = 31 august 2025
            val sisteDagRevurdering = 31 desember 2025
            val revurdering = gittRevurderingForUtvidetVedtakslengde(
                sisteDagMedYtelseFørstegangsbehandling = sisteDagFørstegang,
                sisteDagMedYtelseRevurdering = sisteDagRevurdering,
            )

            val resultat = brevUtlederService.utledBehovForMeldingOmVedtak(
                revurdering.id,
                rettighetsperiode
            )

            assertIs<UtvidVedtakslengde>(resultat, "forventer brevbehov er av typen UtvidVedtakslengdeBrev")
            assertEquals(TypeBrev.VEDTAK_UTVID_VEDTAKSLENGDE, resultat.vedtakslengdeTypeBrev)
            assertEquals(sisteDagRevurdering, resultat.sisteDagMedYtelse)
            assertEquals(sisteDagFørstegang.plusDays(1), resultat.utvidetAapFomDato)
        }

        @ParameterizedTest
        @EnumSource(
            value = TypeBrev::class,
            names = ["VEDTAK_UTVID_VEDTAKSLENGDE", "VEDTAK_FORLENGELSE_UNDER_ETT_ÅR_11_12"]
        )
        fun `forlengelsesbrev får antall barn og gradert dagsats inkludert barnetillegg ved forlengelsens start`(
            forventetTypeBrev: TypeBrev
        ) {
            val revurdering = gittRevurderingForUtvidetVedtakslengde(
                avslagsårsak = if (forventetTypeBrev == TypeBrev.VEDTAK_UTVID_VEDTAKSLENGDE) {
                    null
                } else {
                    setOf(Avslagsårsak.ORDINÆRKVOTE_BRUKT_OPP)
                }
            )
            val førstePeriode = Periode(1 september 2025, 31 oktober 2025)
            val andrePeriode = Periode(1 november 2025, 31 desember 2025)
            gittUnderveisGrunnlag(
                revurdering.id,
                underveisperiode(
                    periode = Periode(førstePeriode.fom, andrePeriode.tom),
                    rettighetsType = RettighetsType.BISTANDSBEHOV,
                    utfall = Utfall.OPPFYLT,
                    fastsattArbeidsevne = Prosent.`0_PROSENT`
                )
            )
            val ytelseVedStart = tilkjentYtelse(Beløp(1000), førstePeriode.tom).let {
                it.copy(
                    antallBarn = 2,
                    barnetilleggsats = Beløp(37),
                    barnetillegg = Beløp(74),
                    graderingGrunnlag = it.graderingGrunnlag.copy(samordningGradering = Prosent(50))
                )
            }
            tilkjentYtelseRepository.lagre(
                revurdering.id,
                tidslinjeOf(
                    førstePeriode to ytelseVedStart,
                    andrePeriode to ytelseVedStart.copy(
                        dagsats = Beløp(1200),
                        antallBarn = 1,
                        barnetillegg = Beløp(37),
                        utbetalingsdato = andrePeriode.tom
                    )
                )
            )

            val resultat = brevUtlederService.utledBehovForMeldingOmVedtak(
                revurdering.id,
                rettighetsperiode
            )

            assertIs<UtvidVedtakslengde>(resultat)
            assertEquals(forventetTypeBrev, resultat.vedtakslengdeTypeBrev)
            assertEquals(førstePeriode.fom, resultat.utvidetAapFomDato)
            val tilkjentYtelse = assertNotNull(resultat.tilkjentYtelse)
            assertEquals(2, tilkjentYtelse.antallBarn)
            assertEquals(Beløp(537), tilkjentYtelse.gradertDagsatsInkludertBarnetillegg)
        }

        @ParameterizedTest(name = "skal utlede brevtype {1} for avslagsårsak {0}")
        @MethodSource("no.nav.aap.behandlingsflyt.behandling.brev.BrevUtlederServiceTest#avslagsårsakTilBrevBehov")
        fun `skal utlede riktig brevbehov for avslagsårsak ved utvidelse under ett år`(
            avslagsårsak: Avslagsårsak,
            forventetTypeBrev: TypeBrev
        ) {
            val revurdering = gittRevurderingForUtvidetVedtakslengde(
                avslagsårsak = setOf(avslagsårsak),
            )

            val resultat = brevUtlederService.utledBehovForMeldingOmVedtak(
                revurdering.id,
                rettighetsperiode
            )

            assertIs<UtvidVedtakslengde>(resultat)
            assertEquals(forventetTypeBrev, resultat.vedtakslengdeTypeBrev)
        }

        @Test
        @Disabled("MANGLENDE_DOKUMENTASJON er ikke en avslagsårsak som kan oppstå.")
        fun `skal feile ved ustøttet avslagsårsak ved utvidelse under ett år`() {
            val revurdering = gittRevurderingForUtvidetVedtakslengde(
                avslagsårsak = setOf(Avslagsårsak.MANGLENDE_DOKUMENTASJON)
            )

            assertThrows<IllegalArgumentException> {
                brevUtlederService.utledBehovForMeldingOmVedtak(revurdering.id, rettighetsperiode)
            }
        }

        @Test
        fun `skal prioritere avslagsårsak med høyest prioritet ved flere avslagsårsaker`() {
            val revurdering = gittRevurderingForUtvidetVedtakslengde(
                avslagsårsak = setOf(
                    Avslagsårsak.ANNEN_FULL_YTELSE,
                    Avslagsårsak.BRUKER_OVER_67
                )
            )

            val resultat = brevUtlederService.utledBehovForMeldingOmVedtak(revurdering.id, rettighetsperiode)

            assertIs<UtvidVedtakslengde>(resultat)
            assertEquals(TypeBrev.VEDTAK_FORLENGELSE_UNDER_ETT_ÅR_11_4, resultat.vedtakslengdeTypeBrev)
        }

        @Test
        fun `manuell utvidelse gir 11-27-brev når annen full ytelse er eneste opphørsårsak`() {
            val revurdering = gittRevurderingForUtvidetVedtakslengde(
                avslagsårsak = setOf(Avslagsårsak.ANNEN_FULL_YTELSE),
                vurderingsbehov = Vurderingsbehov.VEDTAKSLENGDE_MANUELT
            )

            val resultat = brevUtlederService.utledBehovForMeldingOmVedtak(revurdering.id, rettighetsperiode)

            assertIs<UtvidVedtakslengde>(resultat)
            assertEquals(TypeBrev.VEDTAK_FORLENGELSE_UNDER_ETT_ÅR_11_27, resultat.typeBrev)
            assertEquals(1 september 2025, resultat.utvidetAapFomDato)
            assertEquals(31 desember 2025, resultat.sisteDagMedYtelse)
        }

        @Test
        fun `manuell utvidelse gir endringsbrev når annen full ytelse ikke er eneste opphørsårsak`() {
            val revurdering = gittRevurderingForUtvidetVedtakslengde(
                avslagsårsak = setOf(Avslagsårsak.ANNEN_FULL_YTELSE, Avslagsårsak.IKKE_NOK_REDUSERT_ARBEIDSEVNE),
                vurderingsbehov = Vurderingsbehov.VEDTAKSLENGDE_MANUELT
            )

            val resultat = brevUtlederService.utledBehovForMeldingOmVedtak(revurdering.id, rettighetsperiode)

            assertEquals(VedtakEndring, resultat)
        }

        @Test
        fun `manuell utvidelse gir endringsbrev når vedtaket også innvilger AAP etter opphøret`() {
            val revurdering = gittRevurderingForUtvidetVedtakslengde(
                sisteDagMedYtelseRevurdering = 31 oktober 2025,
                avslagsårsak = setOf(Avslagsårsak.ANNEN_FULL_YTELSE),
                vurderingsbehov = Vurderingsbehov.VEDTAKSLENGDE_MANUELT
            )
            gittUnderveisGrunnlag(
                revurdering.id,
                underveisperiode(
                    periode = Periode(1 januar 2025, 31 oktober 2025),
                    rettighetsType = RettighetsType.BISTANDSBEHOV,
                    utfall = Utfall.OPPFYLT
                ),
                underveisperiode(
                    periode = Periode(1 desember 2025, 31 desember 2025),
                    rettighetsType = RettighetsType.BISTANDSBEHOV,
                    utfall = Utfall.OPPFYLT
                )
            )

            val resultat = brevUtlederService.utledBehovForMeldingOmVedtak(revurdering.id, rettighetsperiode)

            assertEquals(VedtakEndring, resultat)
        }

        private fun gittRevurderingForUtvidetVedtakslengde(
            sisteDagMedYtelseFørstegangsbehandling: LocalDate = 31 august 2025,
            sisteDagMedYtelseRevurdering: LocalDate = 31 desember 2025,
            avslagsårsak: Set<Avslagsårsak>? = null,
            vurderingsbehov: Vurderingsbehov = Vurderingsbehov.UTVID_VEDTAKSLENGDE
        ): Behandling {
            val førstegangsbehandling = gittBehandling(
                typeBehandling = TypeBehandling.Førstegangsbehandling,
                status = Status.AVSLUTTET,
                årsakTilOpprettelse = ÅrsakTilOpprettelse.SØKNAD,
                vurderingsbehov = emptyList()
            )
            gittDynamiskUnderveisGrunnlag(
                behandlingId = førstegangsbehandling.id,
                sisteDagMedYtelse = sisteDagMedYtelseFørstegangsbehandling,
                rettighetsType = RettighetsType.BISTANDSBEHOV
            )

            val revurdering = gittBehandling(
                typeBehandling = TypeBehandling.Revurdering,
                status = Status.OPPRETTET,
                årsakTilOpprettelse = ÅrsakTilOpprettelse.UTVID_VEDTAKSLENGDE,
                vurderingsbehov = listOf(vurderingsbehov),
                forrigeBehandlingId = førstegangsbehandling.id
            )
            gittDynamiskUnderveisGrunnlag(
                behandlingId = revurdering.id,
                førsteDagMedYtelse = if (vurderingsbehov == Vurderingsbehov.VEDTAKSLENGDE_MANUELT) {
                    1 januar 2025
                } else {
                    sisteDagMedYtelseFørstegangsbehandling.plusDays(1)
                },
                sisteDagMedYtelse = sisteDagMedYtelseRevurdering,
                rettighetsType = RettighetsType.BISTANDSBEHOV
            )

            if (avslagsårsak != null) {
                stansOpphørRepository.lagre(
                    revurdering.id, StansOpphørGrunnlag(
                        setOf(
                            GjeldendeStansEllerOpphør(
                                fom = sisteDagMedYtelseRevurdering.plusDays(1),
                                opprettet = Instant.now(),
                                vurdertIBehandling = revurdering.id,
                                vurdering = StansEllerOpphør.fraÅrsaker(avslagsårsak),
                            )
                        )
                    )
                )
            }

            return revurdering
        }
    }

    @Nested
    inner class TestGruppe_Arbeidssøkerbrev_11_17 {
        @Test
        fun `utledBehov legger ved sisteDagMedYtelse & datoAvklartForJobbsøk i faktagrunnlag for 11-17 brev ved revurdering`() {
            val førstegangsbehandling = gittBehandling(
                typeBehandling = TypeBehandling.Førstegangsbehandling,
                status = Status.AVSLUTTET,
                årsakTilOpprettelse = ÅrsakTilOpprettelse.SØKNAD,
                vurderingsbehov = emptyList()
            )

            gittUnderveisGrunnlag(
                førstegangsbehandling.id, underveisperiode(
                    periode = Periode(1 januar 2025, 31 august 2025),
                    rettighetsType = RettighetsType.BISTANDSBEHOV,
                    utfall = Utfall.OPPFYLT,
                )
            )

            val revurdering = gittBehandling(
                typeBehandling = TypeBehandling.Revurdering,
                status = Status.OPPRETTET,
                årsakTilOpprettelse = ÅrsakTilOpprettelse.HELSEOPPLYSNINGER,
                vurderingsbehov = listOf(Vurderingsbehov.SYKDOM_ARBEVNE_BEHOV_FOR_BISTAND),
                forrigeBehandlingId = førstegangsbehandling.id
            )
            val datoAvklartForJobbsøk = 2 januar 2025
            val sisteDagMedYtelse = 31 august 2025
            gittUnderveisGrunnlag(
                revurdering.id,
                underveisperiode(
                    periode = Periode(datoAvklartForJobbsøk, sisteDagMedYtelse),
                    rettighetsType = RettighetsType.ARBEIDSSØKER,
                    utfall = Utfall.OPPFYLT,
                )
            )

            val resultat = brevUtlederService.utledBehovForMeldingOmVedtak(revurdering.id, rettighetsperiode)

            assertIs<Arbeidssøker>(resultat, "forventer brevbehov er av typen Arbeidssøker (11-17)")
            assertEquals(sisteDagMedYtelse, resultat.sisteDagMedYtelse)
            assertEquals(datoAvklartForJobbsøk, resultat.datoAvklartForJobbsøk)
        }

        @Test
        fun `skal utlede brev etter rettighetstype § 11-17 ved innvilgelse av revurdering`() {
            val førstegangsbehandling = gittBehandling(TypeBehandling.Førstegangsbehandling)
            gittUnderveisGrunnlag(
                førstegangsbehandling.id,
                underveisperiode(
                    periode = Periode(1 januar 2025, 31 desember 2025),
                    rettighetsType = RettighetsType.BISTANDSBEHOV,
                    utfall = Utfall.IKKE_OPPFYLT,
                )
            )
            val revurdering = gittBehandling(
                typeBehandling = TypeBehandling.Revurdering,
                forrigeBehandlingId = førstegangsbehandling.id,
                vurderingsbehov = listOf(Vurderingsbehov.OVERGANG_ARBEID)
            )
            gittUnderveisGrunnlag(
                førstegangsbehandling.id,
                underveisperiode(
                    periode = Periode(1 januar 2023, 31 desember 2023),
                    rettighetsType = RettighetsType.BISTANDSBEHOV,
                    utfall = Utfall.OPPFYLT,
                )
            )
            gittUnderveisGrunnlag(
                førstegangsbehandling.id,
                underveisperiode(
                    periode = Periode(1 januar 2023, 31 desember 2023),
                    rettighetsType = RettighetsType.BISTANDSBEHOV,
                    utfall = Utfall.OPPFYLT,
                )
            )
            gittUnderveisGrunnlag(
                revurdering.id,
                underveisperiode(
                    periode = Periode(1 januar 2023, 28 februar 2023),
                    rettighetsType = RettighetsType.BISTANDSBEHOV,
                    utfall = Utfall.OPPFYLT,
                ),
                underveisperiode(
                    periode = Periode(1 mars 2023, 31 desember 2023),
                    rettighetsType = RettighetsType.ARBEIDSSØKER,
                    utfall = Utfall.OPPFYLT,
                )
            )

            val resultat = brevUtlederService.utledBehovForMeldingOmVedtak(
                revurdering.id,
                Periode(1 januar 2023, 31 desember 2023)
            )

            assertIs<Arbeidssøker>(resultat, "brevbehov er av type Arbeidssøker")
        }
    }

    @Nested
    inner class TestGruppe_VurderesForUføreBrev_11_18 {
        @Test
        fun `skal utlede brev etter rettighetstype § 11-18 ved førstegangsbehandling`() {
            val kravdatoUføretrygd = 20 februar 2023
            val behandling = gittBehandling(TypeBehandling.Førstegangsbehandling)
            val førsteDagMedYtelse = 1 januar 2025
            val sisteDagMedYtelse = 31 august 2025
            gittUnderveisGrunnlag(
                behandling.id,
                underveisperiode(
                    periode = Periode(førsteDagMedYtelse, sisteDagMedYtelse),
                    rettighetsType = RettighetsType.VURDERES_FOR_UFØRETRYGD,
                    utfall = Utfall.OPPFYLT,
                ),
            )
            overgangUføreRepository.lagre(
                behandling.id,
                listOf(
                    OvergangUføreVurdering(
                        begrunnelse = "test",
                        brukerHarSøktOmUføretrygd = true,
                        brukerHarFåttVedtakOmUføretrygd = UføreSøknadVedtakResultat.NEI,
                        brukerRettPåAAP = true,
                        fom = kravdatoUføretrygd,
                        tom = sisteDagMedYtelse,
                        vurdertAv = Bruker("meg"),
                        vurdertIBehandling = behandling.id,
                        opprettet = Instant.now(),
                    )
                )
            )

            val resultat = brevUtlederService.utledBehovForMeldingOmVedtak(behandling.id, rettighetsperiode)

            assertIs<VurderesForUføretrygdV2>(resultat, "forventer brevbehov er av typen 11-18 V2")
            assertEquals(sisteDagMedYtelse, resultat.uføreVurdering.sisteDagMedYtelse)
            assertEquals(kravdatoUføretrygd, resultat.uføreVurdering.kravdatoUføretrygd)
            assertNull(resultat.ordinærAAP)
        }

        @Test
        fun `skal utlede brev etter rettighetstype § 11-18 ved revurdering`() {
            val førstegangsbehandling = gittBehandling(TypeBehandling.Førstegangsbehandling)
            val revurdering = gittBehandling(
                typeBehandling = TypeBehandling.Revurdering,
                forrigeBehandlingId = førstegangsbehandling.id,
                vurderingsbehov = listOf(Vurderingsbehov.OVERGANG_UFORE)
            )
            gittUnderveisGrunnlag(
                førstegangsbehandling.id,
                underveisperiode(
                    periode = Periode(1 januar 2023, 31 desember 2023),
                    rettighetsType = RettighetsType.BISTANDSBEHOV,
                    utfall = Utfall.OPPFYLT,
                )
            )
            val sisteDagMedYtelse = 31 desember 2023
            gittUnderveisGrunnlag(
                revurdering.id,
                underveisperiode(
                    periode = Periode(1 januar 2023, 28 februar 2023),
                    rettighetsType = RettighetsType.BISTANDSBEHOV,
                    utfall = Utfall.OPPFYLT,
                ),
                underveisperiode(
                    periode = Periode(1 mars 2023, sisteDagMedYtelse),
                    rettighetsType = RettighetsType.VURDERES_FOR_UFØRETRYGD,
                    utfall = Utfall.OPPFYLT,
                )
            )
            beregningsgrunnlagRepository.lagre(
                revurdering.id, Grunnlag11_19(
                    grunnlaget = GUnit(2),
                    erGjennomsnitt = false,
                    gjennomsnittligInntektIG = GUnit(0),
                    inntekter = listOf(
                        grunnlagInntekt(2024, 220_000),
                        grunnlagInntekt(2023, 210_000),
                        grunnlagInntekt(2022, 200_000),
                    )
                )
            )
            val kravdatoUføretrygd = LocalDate.of(2023, 2, 20)
            beregningVurderingRepository.lagre(
                revurdering.id,
                BeregningstidspunktVurdering(
                    begrunnelse = "",
                    nedsattArbeidsevneEllerStudieevneDato = kravdatoUføretrygd,
                    ytterligereNedsattBegrunnelse = null,
                    ytterligereNedsattArbeidsevneDato = null,
                    vurdertAv = Bruker("")
                )
            )
            vedtakRepository.lagre(
                revurdering.id,
                LocalDateTime.now(),
                kravdatoUføretrygd
            )
            overgangUføreRepository.lagre(
                revurdering.id,
                listOf(
                    OvergangUføreVurdering(
                        begrunnelse = "test",
                        brukerHarSøktOmUføretrygd = true,
                        brukerHarFåttVedtakOmUføretrygd = UføreSøknadVedtakResultat.NEI,
                        brukerRettPåAAP = true,
                        fom = kravdatoUføretrygd,
                        tom = sisteDagMedYtelse,
                        vurdertAv = Bruker("meg"),
                        vurdertIBehandling = revurdering.id,
                        opprettet = Instant.now(),
                    )
                )
            )

            assertThat(
                brevUtlederService.utledBehovForMeldingOmVedtak(
                    revurdering.id,
                    Periode(1 januar 2023, 31 desember 2023)
                )
            ).isEqualTo(
                VurderesForUføretrygdV2(
                    uføreVurdering = UføreVurdering(
                        kravdatoUføretrygd = kravdatoUføretrygd,
                        sisteDagMedYtelse = sisteDagMedYtelse,
                    ),
                    ordinærAAP = null,
                    harPeriodeMed11_6 = true,
                    harPeriodeMed11_18 = true,
                    erFørstegangsbehandling = false
                )
            )
        }
    }

    @Nested
    inner class TestGruppe_Innvilget_11_18 {
        @Test
        fun `utleder brevgrunnlag for brukere som får innvilget 11-18 i en førstegangsbehandling`() {
            val behandling = gittBehandling(TypeBehandling.Førstegangsbehandling)
            val kravdatoUføretrygd = virkningstidspunkt.plusMonths(1)
            val førsteDagMedYtelse = virkningstidspunkt
            val sisteDagMedOrdinærYtelse = kravdatoUføretrygd.minusDays(1)
            gittUnderveisGrunnlag(
                behandling.id,
                underveisperiode(
                    periode = Periode(førsteDagMedYtelse, `sisteDagMedOrdinærYtelse`),
                    rettighetsType = RettighetsType.BISTANDSBEHOV,
                    utfall = Utfall.OPPFYLT,
                ),
                underveisperiode(
                    periode = Periode(kravdatoUføretrygd, kravdatoUføretrygd.plusMonths(8)),
                    rettighetsType = RettighetsType.VURDERES_FOR_UFØRETRYGD,
                    utfall = Utfall.OPPFYLT,
                )
            )

            beregningsgrunnlagRepository.lagre(
                behandling.id, Grunnlag11_19(
                    grunnlaget = GUnit(2),
                    erGjennomsnitt = false,
                    gjennomsnittligInntektIG = GUnit(0),
                    inntekter = listOf(
                        grunnlagInntekt(2024, 220_000),
                        grunnlagInntekt(2023, 210_000),
                        grunnlagInntekt(2022, 200_000),
                    )
                )
            )

            overgangUføreRepository.lagre(
                behandling.id,
                listOf(
                    OvergangUføreVurdering(
                        begrunnelse = "test",
                        brukerHarSøktOmUføretrygd = true,
                        brukerHarFåttVedtakOmUføretrygd = UføreSøknadVedtakResultat.NEI,
                        brukerRettPåAAP = true,
                        fom = kravdatoUføretrygd,
                        tom = kravdatoUføretrygd.plusMonths(8),
                        vurdertAv = Bruker("meg"),
                        vurdertIBehandling = behandling.id,
                        opprettet = Instant.now(),
                    )
                )
            )

            val utledBehovForMeldingOmVedtak =
                brevUtlederService.utledBehovForMeldingOmVedtak(behandling.id, rettighetsperiode)

            // sjekk om vi ikke kan løse dette på en litt smoothere måte 🤔
            val felt = "ordinærAAP.grunnlagBeregning.beregningsgrunnlag"
            assertThat(utledBehovForMeldingOmVedtak)
                .extracting(felt)
                .isNotNull()

            assertThat(utledBehovForMeldingOmVedtak)
                .usingRecursiveComparison()
                .ignoringFields(felt)
                .isEqualTo(
                    VurderesForUføretrygdV2(
                        uføreVurdering = UføreVurdering(
                            kravdatoUføretrygd = kravdatoUføretrygd,
                            sisteDagMedYtelse = kravdatoUføretrygd.plusMonths(8),
                        ),
                        ordinærAAP = OrdinærInnvilgelse(
                            virkningstidspunkt = førsteDagMedYtelse,
                            sisteDagMedYtelse = kravdatoUføretrygd.plusMonths(8),
                            grunnlagBeregning = GrunnlagBeregning(
                                beregningstidspunkt = null,
                                inntekterPerÅr = listOf(
                                    InntektPerÅr(Year.of(2024), inntekt = BigDecimal("220000.00")),
                                    InntektPerÅr(Year.of(2023), inntekt = BigDecimal("210000.00")),
                                    InntektPerÅr(Year.of(2022), inntekt = BigDecimal("200000.00")),
                                ),
                                beregningsgrunnlag = null,
                                beregningsutfallKategori = null // kun satt i dev (Miljø.erDev())
                            ),
                            tilkjentYtelse = null,
                            sykdomsvurdering = null,
                            forholdTilAndreYtelser = null,
                            yrkesskadeBeregning = null,
                            foreldreansvarVurderinger = emptyList(),
                            meldepliktGrunnlag = null,
                            yrkesSkadeISøknadIkkeIRegister = false
                        ),
                        harPeriodeMed11_6 = true,
                        harPeriodeMed11_18 = true,
                        erFørstegangsbehandling = true
                    )
                )
        }

        @Test
        fun `utleder brevgrunnlag for brukere som får innvilget 11-18 i en revurdering`() {
            val behandling = gittBehandling(TypeBehandling.Revurdering)
            val kravdatoUføretrygd = virkningstidspunkt.plusMonths(1)
            gittUnderveisGrunnlag(
                behandling.id,
                underveisperiode(
                    periode = Periode(kravdatoUføretrygd, kravdatoUføretrygd.plusMonths(8)),
                    rettighetsType = RettighetsType.VURDERES_FOR_UFØRETRYGD,
                    utfall = Utfall.OPPFYLT,
                )
            )

            overgangUføreRepository.lagre(
                behandling.id,
                listOf(
                    OvergangUføreVurdering(
                        begrunnelse = "test",
                        brukerHarSøktOmUføretrygd = true,
                        brukerHarFåttVedtakOmUføretrygd = UføreSøknadVedtakResultat.NEI,
                        brukerRettPåAAP = true,
                        fom = kravdatoUføretrygd,
                        tom = kravdatoUføretrygd.plusMonths(8),
                        vurdertAv = Bruker("meg"),
                        vurdertIBehandling = behandling.id,
                        opprettet = Instant.now(),
                    )
                )
            )

            val utledBehovForMeldingOmVedtak =
                brevUtlederService.utledBehovForMeldingOmVedtak(behandling.id, rettighetsperiode)

            assertThat(utledBehovForMeldingOmVedtak)
                .isEqualTo(
                    VurderesForUføretrygdV2(
                        uføreVurdering = UføreVurdering(
                            kravdatoUføretrygd = kravdatoUføretrygd,
                            sisteDagMedYtelse = kravdatoUføretrygd.plusMonths(8),
                        ),
                        ordinærAAP = null,
                        harPeriodeMed11_6 = false,
                        harPeriodeMed11_18 = true,
                        erFørstegangsbehandling = false
                    )
                )
        }
    }

    @Nested
    @RestoreSystemProperties
    inner class TestGruppe_AutomatiskStans1118 {
        @ParameterizedTest(name = "skal utlede {1} når bruker har fått vedtak om uføretrygd = {0}")
        @MethodSource("no.nav.aap.behandlingsflyt.behandling.brev.BrevUtlederServiceTest#automatiskStans1118Brevtyper")
        fun `skal utlede automatisk opphørsbrev ved revurdering for § 11-18`(
            brukerHarFåttVedtakOmUføretrygd: UføreSøknadVedtakResultat,
            forventetTypeBrev: TypeBrev,
        ) {
            val revurdering = gittRevurderingForAutomatiskStans1118(brukerHarFåttVedtakOmUføretrygd)
            val resultat = brevUtlederServiceMedAutomatiskStans1118.utledBehovForMeldingOmVedtak(
                revurdering.id,
                rettighetsperiode
            )

            assertNotNull(resultat)
            assertEquals(forventetTypeBrev, resultat.typeBrev)
        }

        private fun gittRevurderingForAutomatiskStans1118(
            brukerHarFåttVedtakOmUføretrygd: UføreSøknadVedtakResultat,
        ): Behandling {
            val førstegangsbehandling = gittBehandling(TypeBehandling.Førstegangsbehandling)
            val revurdering = gittBehandling(
                typeBehandling = TypeBehandling.Revurdering,
                forrigeBehandlingId = førstegangsbehandling.id,
                årsakTilOpprettelse = ÅrsakTilOpprettelse.UFØRE_VEDTAK_HENDELSE,
                vurderingsbehov = listOf(Vurderingsbehov.OVERGANG_UFORE),
            )

            gittUnderveisGrunnlag(
                førstegangsbehandling.id,
                underveisperiode(
                    periode = Periode(1 januar 2023, 31 desember 2023),
                    rettighetsType = RettighetsType.BISTANDSBEHOV,
                    utfall = Utfall.OPPFYLT,
                )
            )
            gittUnderveisGrunnlag(
                revurdering.id,
                underveisperiode(
                    periode = Periode(1 januar 2023, 28 februar 2023),
                    rettighetsType = RettighetsType.BISTANDSBEHOV,
                    utfall = Utfall.OPPFYLT,
                ),
                underveisperiode(
                    periode = Periode(1 mars 2023, 31 desember 2023),
                    rettighetsType = RettighetsType.VURDERES_FOR_UFØRETRYGD,
                    utfall = Utfall.OPPFYLT,
                ),
            )
            beregningsgrunnlagRepository.lagre(
                revurdering.id,
                Grunnlag11_19(
                    grunnlaget = GUnit(2),
                    erGjennomsnitt = false,
                    gjennomsnittligInntektIG = GUnit(0),
                    inntekter = listOf(
                        grunnlagInntekt(2024, 220_000),
                        grunnlagInntekt(2023, 210_000),
                        grunnlagInntekt(2022, 200_000),
                    )
                )
            )
            val kravdatoUføretrygd = LocalDate.of(2023, 2, 20)
            beregningVurderingRepository.lagre(
                revurdering.id,
                BeregningstidspunktVurdering(
                    begrunnelse = "",
                    nedsattArbeidsevneEllerStudieevneDato = kravdatoUføretrygd,
                    ytterligereNedsattBegrunnelse = null,
                    ytterligereNedsattArbeidsevneDato = null,
                    vurdertAv = Bruker("")
                )
            )
            vedtakRepository.lagre(revurdering.id, LocalDateTime.now(), kravdatoUføretrygd)
            overgangUføreRepository.lagre(
                revurdering.id,
                listOf(
                    OvergangUføreVurdering(
                        begrunnelse = "test",
                        brukerHarSøktOmUføretrygd = true,
                        brukerHarFåttVedtakOmUføretrygd = brukerHarFåttVedtakOmUføretrygd,
                        brukerRettPåAAP = true,
                        fom = kravdatoUføretrygd,
                        tom = 31 desember 2023,
                        vurdertAv = SYSTEMBRUKER,
                        vurdertIBehandling = revurdering.id,
                        opprettet = Instant.now(),
                    )
                )
            )

            return revurdering
        }
    }

    @RestoreSystemProperties
    @Nested
    inner class TestGruppe_BeregningsutfallKategori {

        @BeforeEach
        fun settDevMiljø() {
            System.setProperty("NAIS_CLUSTER_NAME", "dev-gcp")
        }

        @Disabled // finn ut av hva som skal settes av faktagrunnlag for revurdering
        @Test
        fun `utleder SISTE_AAR når siste år er bestemmende`() {
            val (_, revurdering) = gittRevurderingMedGrunnlag(
                grunnlag = Grunnlag11_19(
                    grunnlaget = GUnit(2),
                    erGjennomsnitt = false,
                    gjennomsnittligInntektIG = GUnit(0),
                    inntekter = listOf(grunnlagInntekt(2024, 220_000))
                )
            )

            val resultat = brevUtlederService.utledBehovForMeldingOmVedtak(revurdering.id, rettighetsperiode)

            assertIs<VurderesForUføretrygdV2>(resultat)
            assertEquals(
                GrunnlagBeregning.BeregningsutfallKategori.SISTE_AAR,
                resultat.ordinærAAP?.grunnlagBeregning?.beregningsutfallKategori
            )
        }

        @Disabled // finn ut av hva som skal settes av faktagrunnlag for revurdering
        @Test
        fun `utleder GJENNOMSNITT når gjennomsnitt er bestemmende`() {
            val (_, revurdering) = gittRevurderingMedGrunnlag(
                grunnlag = Grunnlag11_19(
                    grunnlaget = GUnit(2),
                    erGjennomsnitt = true,
                    gjennomsnittligInntektIG = GUnit(0),
                    inntekter = listOf(grunnlagInntekt(2024, 220_000))
                )
            )

            val resultat = brevUtlederService.utledBehovForMeldingOmVedtak(revurdering.id, rettighetsperiode)

            assertIs<VurderesForUføretrygdV2>(resultat)
            assertEquals(
                GrunnlagBeregning.BeregningsutfallKategori.GJENNOMSNITT,
                resultat.ordinærAAP?.grunnlagBeregning?.beregningsutfallKategori
            )
        }

        @Disabled // finn ut av hva som skal settes av faktagrunnlag for revurdering
        @Test
        fun `utleder INNTEKT_OVER_6G når inntekt er 6G-begrenset`() {
            val (_, revurdering) = gittRevurderingMedGrunnlag(
                grunnlag = Grunnlag11_19(
                    grunnlaget = GUnit(2),
                    erGjennomsnitt = false,
                    gjennomsnittligInntektIG = GUnit(0),
                    inntekter = listOf(
                        GrunnlagInntekt(
                            år = Year.of(2024),
                            inntektIKroner = Beløp(900_000),
                            grunnbeløp = Beløp(124_028), // G-verdi 2024
                            inntektIG = GUnit("7.26"),   // 900k / 124028 ≈ 7.26G (over 6G)
                            inntekt6GBegrenset = GUnit(6),
                            er6GBegrenset = true,
                        )
                    )
                )
            )

            val resultat = brevUtlederService.utledBehovForMeldingOmVedtak(revurdering.id, rettighetsperiode)

            assertIs<VurderesForUføretrygdV2>(resultat)
            assertEquals(
                GrunnlagBeregning.BeregningsutfallKategori.INNTEKT_OVER_6G,
                resultat.ordinærAAP?.grunnlagBeregning?.beregningsutfallKategori
            )
        }

        @Disabled // finn ut av hva som skal settes av faktagrunnlag for revurdering
        @Test
        fun `utleder GJENNOMSNITT selv om et ikke-brukt år er 6G-begrenset`() {
            // Regresjonstest: tidligere ble INNTEKT_OVER_6G feilaktig valgt fordi koden sjekket
            // om *noen* av de tre inntektsårene var 6G-begrenset, ikke om det *brukte* grunnlaget var det.
            // Eksempel: 2024=500k, 2023=700k (6G-begrenset), 2022=300k → gjennomsnitt brukes, ikke siste år.
            val (_, revurdering) = gittRevurderingMedGrunnlag(
                grunnlag = Grunnlag11_19(
                    grunnlaget = GUnit("4.27"),
                    erGjennomsnitt = true,
                    gjennomsnittligInntektIG = GUnit("4.27"),
                    inntekter = listOf(
                        grunnlagInntekt(2024, 500_000),                          // 4.09G — ikke 6G-begrenset
                        GrunnlagInntekt(
                            // 6.02G — 6G-begrenset, men ikke brukt
                            år = Year.of(2023),
                            inntektIKroner = Beløp(700_000),
                            grunnbeløp = Beløp(116_239),
                            inntektIG = GUnit("6.02"),
                            inntekt6GBegrenset = GUnit(6),
                            er6GBegrenset = true,
                        ),
                        grunnlagInntekt(2022, 300_000),                          // 2.73G — ikke 6G-begrenset
                    )
                )
            )

            val resultat = brevUtlederService.utledBehovForMeldingOmVedtak(revurdering.id, rettighetsperiode)

            assertIs<VurderesForUføretrygdV2>(resultat)
            assertEquals(
                GrunnlagBeregning.BeregningsutfallKategori.GJENNOMSNITT,
                resultat.ordinærAAP?.grunnlagBeregning?.beregningsutfallKategori
            )
        }

        @Test
        fun `utleder MINSTESATS_OVER_25 når minstesats over 25 pst er bestemmende`() {
            val behandling = gittInnvilgelseBehandlingMedGrunnlag(
                grunnlag = Grunnlag11_19(
                    grunnlaget = GUnit(2),
                    erGjennomsnitt = false,
                    gjennomsnittligInntektIG = GUnit(0),
                    inntekter = listOf(grunnlagInntekt(2024, 100_000))
                ),
                minstesats = Minstesats.MINSTESATS_OVER_25
            )

            val resultat = brevUtlederService.utledBehovForMeldingOmVedtak(behandling.id, rettighetsperiode)

            assertIs<Innvilgelse>(resultat)
            assertEquals(
                GrunnlagBeregning.BeregningsutfallKategori.MINSTESATS_OVER_25,
                resultat.grunnlagBeregning?.beregningsutfallKategori
            )
        }

        @Test
        fun `utleder MINSTESATS_UNDER_25 når minstesats under 25 pst er bestemmende`() {
            val behandling = gittInnvilgelseBehandlingMedGrunnlag(
                grunnlag = Grunnlag11_19(
                    grunnlaget = GUnit(2),
                    erGjennomsnitt = false,
                    gjennomsnittligInntektIG = GUnit(0),
                    inntekter = listOf(grunnlagInntekt(2024, 100_000))
                ),
                minstesats = Minstesats.MINSTESATS_UNDER_25
            )

            val resultat = brevUtlederService.utledBehovForMeldingOmVedtak(behandling.id, rettighetsperiode)

            assertIs<Innvilgelse>(resultat)
            assertEquals(
                GrunnlagBeregning.BeregningsutfallKategori.MINSTESATS_UNDER_25,
                resultat.grunnlagBeregning?.beregningsutfallKategori
            )
        }

        private fun gittRevurderingMedGrunnlag(
            grunnlag: Grunnlag11_19,
        ): Pair<Behandling, Behandling> {
            val kravdato = LocalDate.of(2023, 2, 20)
            val sisteDag = 31 desember 2023

            val førstegangsbehandling = gittBehandling(TypeBehandling.Førstegangsbehandling)
            val revurdering = gittBehandling(
                typeBehandling = TypeBehandling.Revurdering,
                forrigeBehandlingId = førstegangsbehandling.id,
                vurderingsbehov = listOf(Vurderingsbehov.OVERGANG_UFORE)
            )
            gittUnderveisGrunnlag(
                førstegangsbehandling.id,
                underveisperiode(Periode(1 januar 2023, sisteDag), RettighetsType.BISTANDSBEHOV, Utfall.OPPFYLT)
            )
            gittUnderveisGrunnlag(
                revurdering.id,
                underveisperiode(Periode(1 januar 2023, 28 februar 2023), RettighetsType.BISTANDSBEHOV, Utfall.OPPFYLT),
                underveisperiode(
                    Periode(1 mars 2023, sisteDag),
                    RettighetsType.VURDERES_FOR_UFØRETRYGD,
                    Utfall.OPPFYLT
                ),
            )
            beregningsgrunnlagRepository.lagre(revurdering.id, grunnlag)
            beregningVurderingRepository.lagre(
                revurdering.id,
                BeregningstidspunktVurdering(
                    begrunnelse = "",
                    nedsattArbeidsevneEllerStudieevneDato = kravdato,
                    ytterligereNedsattBegrunnelse = null,
                    ytterligereNedsattArbeidsevneDato = null,
                    vurdertAv = Bruker("")
                )
            )
            vedtakRepository.lagre(revurdering.id, LocalDateTime.now(), kravdato)
            overgangUføreRepository.lagre(
                revurdering.id,
                listOf(
                    OvergangUføreVurdering(
                        begrunnelse = "test",
                        brukerHarSøktOmUføretrygd = true,
                        brukerHarFåttVedtakOmUføretrygd = UføreSøknadVedtakResultat.NEI,
                        brukerRettPåAAP = true,
                        fom = kravdato,
                        tom = sisteDag,
                        vurdertAv = Bruker("meg"),
                        vurdertIBehandling = revurdering.id,
                        opprettet = Instant.now(),
                    )
                )
            )
            return Pair(førstegangsbehandling, revurdering)
        }

        // brevBehovVurderesForUføretrygd kaller hentGrunnlagBeregning med dato=null, så
        // minstesats-kategorier krever Innvilgelse-scenariet der dato=virkningstidspunkt.
        private fun gittInnvilgelseBehandlingMedGrunnlag(
            grunnlag: Grunnlag11_19,
            minstesats: Minstesats,
        ): Behandling {
            val behandling = gittBehandling(TypeBehandling.Førstegangsbehandling)
            gittUnderveisGrunnlag(
                behandling.id,
                underveisperiode(
                    Periode(virkningstidspunkt, 31 desember 2025),
                    RettighetsType.BISTANDSBEHOV,
                    Utfall.OPPFYLT
                )
            )
            beregningsgrunnlagRepository.lagre(behandling.id, grunnlag)
            beregningVurderingRepository.lagre(
                behandling.id,
                BeregningstidspunktVurdering(
                    begrunnelse = "",
                    nedsattArbeidsevneEllerStudieevneDato = virkningstidspunkt,
                    ytterligereNedsattBegrunnelse = null,
                    ytterligereNedsattArbeidsevneDato = null,
                    vurdertAv = Bruker("")
                )
            )
            val periode = Periode(virkningstidspunkt, 31 desember 2025)
            tilkjentYtelseRepository.lagre(
                behandling.id,
                tidslinjeOf(periode to tilkjentYtelse(Beløp("1000.00"), periode.tom).copy(minsteSats = minstesats)),
            )
            return behandling
        }
    }

    @Nested
    inner class TestGruppe_VedtakEndring {

        @Disabled // hopp over denne midlertidig, må se på hva vi ønsker å teste her og om det kanskje er dekket av en annen test 🤔
        @Test
        fun `skal ikke utlede brev etter rettighetstype § 11-18 ved innvilgelse av revurdering dersom det samme gjelder forrige behandling`() {
            val førstegangsbehandling = gittBehandling(TypeBehandling.Førstegangsbehandling)
            val revurdering = gittBehandling(
                typeBehandling = TypeBehandling.Revurdering,
                forrigeBehandlingId = førstegangsbehandling.id,
                vurderingsbehov = listOf(Vurderingsbehov.OVERGANG_UFORE)
            )
            gittUnderveisGrunnlag(
                førstegangsbehandling.id,
                underveisperiode(
                    periode = Periode(1 januar 2023, 31 desember 2023),
                    rettighetsType = RettighetsType.VURDERES_FOR_UFØRETRYGD,
                    utfall = Utfall.OPPFYLT,
                )
            )
            gittUnderveisGrunnlag(
                revurdering.id,
                underveisperiode(
                    periode = Periode(1 januar 2023, 31 desember 2023),
                    rettighetsType = RettighetsType.VURDERES_FOR_UFØRETRYGD,
                    utfall = Utfall.OPPFYLT,
                )
            )

            assertThat(brevUtlederService.utledBehovForMeldingOmVedtak(
                revurdering.id,
                Periode(1 januar 2023, 31 desember 2023)
            )).isEqualTo(
                VedtakEndring
            )
        }

        @Test
        fun `skal ikke utlede brev etter rettighetstype § 11-17 ved innvilgelse av revurdering dersom det samme gjelder forrige behandling`() {
            val forrigeBehandling = gittBehandling(typeBehandling = TypeBehandling.Revurdering)
            val revurdering = gittBehandling(
                typeBehandling = TypeBehandling.Revurdering,
                forrigeBehandlingId = forrigeBehandling.id,
                vurderingsbehov = listOf(Vurderingsbehov.OVERGANG_ARBEID)
            )
            gittUnderveisGrunnlag(
                forrigeBehandling.id,
                underveisperiode(
                    periode = Periode(1 januar 2023, 31 desember 2023),
                    rettighetsType = RettighetsType.ARBEIDSSØKER,
                    utfall = Utfall.OPPFYLT,
                )
            )
            gittUnderveisGrunnlag(
                revurdering.id,
                underveisperiode(
                    periode = Periode(1 januar 2023, 31 desember 2023),
                    rettighetsType = RettighetsType.ARBEIDSSØKER,
                    utfall = Utfall.OPPFYLT,
                )
            )

            assertThat(
                brevUtlederService.utledBehovForMeldingOmVedtak(
                    revurdering.id,
                    Periode(1 januar 2023, 31 desember 2023)
                )
            ).isEqualTo(VedtakEndring)
        }

        @Test
        fun `skal utlede brevtype VedtakEndring når et aktivitetsplikt brudd omgjøres`() {
            val aktivitetspliktBehandling = gittBehandling(
                typeBehandling = TypeBehandling.Aktivitetsplikt,
                årsakTilOpprettelse = ÅrsakTilOpprettelse.AKTIVITETSPLIKT,
            )
            aktivitetspliktRepository.lagre(
                aktivitetspliktBehandling.id,
                listOf(aktivitetspliktBruddOppfylt(aktivitetspliktBehandling.id))
            )

            assertThat(
                brevUtlederService.utledBehovForMeldingOmVedtak(aktivitetspliktBehandling.id, rettighetsperiode)
            ).isEqualTo(
                VedtakEndring
            )
        }

        @Test
        fun `skal utlede brevtype VedtakEndring når nyeste aktivitetsplikt brudd omgjøres`() {
            val aktivitetspliktBehandling = gittBehandling(
                typeBehandling = TypeBehandling.Aktivitetsplikt,
                årsakTilOpprettelse = ÅrsakTilOpprettelse.AKTIVITETSPLIKT,
            )

            val gammelBruddDato = LocalDate.now().minusDays(100)
            aktivitetspliktRepository.lagre(
                aktivitetspliktBehandling.id,
                listOf(
                    aktivitetspliktBrudd(BehandlingId(100), fra = gammelBruddDato),
                    aktivitetspliktBrudd(BehandlingId(101), fra = gammelBruddDato.plusDays(1)),
                    aktivitetspliktBrudd(BehandlingId(102)),
                    aktivitetspliktBruddOppfylt(aktivitetspliktBehandling.id)
                )
            )

            assertThat(
                brevUtlederService.utledBehovForMeldingOmVedtak(aktivitetspliktBehandling.id, rettighetsperiode)
            ).isEqualTo(
                VedtakEndring
            )
        }

    }

    @Nested
    inner class TestGruppe_InnvilgelseBrev {
        @Test
        fun `utledBehov legger ved sisteDagMedYtelse i faktagrunnlag for Innvilgelse-brev`() {
            val behandling = gittBehandling(TypeBehandling.Førstegangsbehandling)
            val førsteDagMedYtelse = 1 januar 2025
            val sisteDagMedYtelse = 31 august 2025
            gittUnderveisGrunnlag(
                behandling.id,
                underveisperiode(
                    periode = Periode(førsteDagMedYtelse, sisteDagMedYtelse),
                    rettighetsType = RettighetsType.BISTANDSBEHOV,
                    utfall = Utfall.OPPFYLT,
                ),
            )

            val resultat = brevUtlederService.utledBehovForMeldingOmVedtak(behandling.id, rettighetsperiode)

            assertIs<Innvilgelse>(resultat, "forventer brevbehov er av typen Innvilgelse")
            assertEquals(sisteDagMedYtelse, resultat.sisteDagMedYtelse)
        }

        @Test
        fun `utledBehov legger ved 3 alternative beløp for årlig ytelse i faktagrunnlag for Innvilgelse-brev`() {
            val behandling = gittBehandling(TypeBehandling.Førstegangsbehandling)
            gittUnderveisGrunnlag(
                behandling.id,
                underveisperiode(
                    periode = Periode(1 januar 2025, 31 august 2025),
                    rettighetsType = RettighetsType.BISTANDSBEHOV,
                    utfall = Utfall.OPPFYLT,
                ),
            )
            val dagsats = Beløp("1000.00")
            tilkjentYtelseRepository.lagre(
                behandling.id,
                stubTilkjentYtelse(dagsats),
            )

            val resultat = brevUtlederService.utledBehovForMeldingOmVedtak(behandling.id, rettighetsperiode)

            assertIs<Innvilgelse>(resultat, "forventer brevbehov er av typen Innvilgelse")

            assertNotNull(resultat.tilkjentYtelse, "tilkjent ytelse må eksistere")
            // Gitt tilkjent dagsats på 1000.00 NOK, så skal årligYtelse være dagsats x 260 dager for fullt år
            val forventetÅrligYtelse = dagsats.multiplisert(260)
            assertEquals(forventetÅrligYtelse, resultat.tilkjentYtelse.årligYtelse)

            val minsteÅrligeYtelseGUnit: GUnit = MINSTE_ÅRLIG_YTELSE_TIDSLINJE.segment(virkningstidspunkt)?.verdi!!
            // MinsteÅrligYtelse som faktagrunnlag til brevforhåndsvisning er et statisk beløp og sammenfaller kun med
            // beregnet dagsats når dagsats også er beregnet fra minstesats. testen hardkoder dagsats til 1000.00 NOK
            val grunnbeløp = Grunnbeløp.tilTidslinje().segment(virkningstidspunkt)?.verdi
            val forventetMinsteÅrligYtelse = grunnbeløp?.multiplisert(minsteÅrligeYtelseGUnit)
            assertEquals(forventetMinsteÅrligYtelse, resultat.tilkjentYtelse.minsteÅrligYtelse)

            val forventetMinsteÅrligYtelseUnder25 = grunnbeløp?.multiplisert(minsteÅrligeYtelseGUnit.toTredjedeler())
            assertEquals(forventetMinsteÅrligYtelseUnder25, resultat.tilkjentYtelse.minsteÅrligYtelseUnder25)
        }

        @Test
        fun `skal hente ut sykdomsvurdering ved innvilgelse`() {
            val behandling = gittBehandling(TypeBehandling.Førstegangsbehandling)
            gittUnderveisGrunnlag(
                behandling.id,
                underveisperiode(
                    periode = Periode(1 januar 2025, 31 august 2025),
                    rettighetsType = RettighetsType.BISTANDSBEHOV,
                    utfall = Utfall.OPPFYLT,
                ),
            )
            sykdomsvurderingForBrevRepository.lagre(behandling.id, sykdomsvurderingForBrevGrunnlag())

            val resultat = brevUtlederService.utledBehovForMeldingOmVedtak(behandling.id, rettighetsperiode)

            assertIs<Innvilgelse>(resultat, "brevbehov er av type Innvilgelse")
            assertEquals("Vurdering av sykdom", resultat.sykdomsvurdering)
        }

        @Test
        fun `skal få innvilgelsesbrev etter avslag`() {
            val førstegangsbehandling = gittBehandling()
            val revurdering = gittBehandling(forrigeBehandlingId = førstegangsbehandling.id)

            gittUnderveisGrunnlag(
                førstegangsbehandling.id,
                underveisperiode(
                    periode = Periode(virkningstidspunkt, virkningstidspunkt.plusYears(1)),
                    utfall = Utfall.IKKE_OPPFYLT,
                    rettighetsType = null
                ),
            )

            gittUnderveisGrunnlag(
                revurdering.id,
                underveisperiode(
                    periode = Periode(virkningstidspunkt, virkningstidspunkt.plusDays(14)),
                    utfall = Utfall.IKKE_OPPFYLT,
                    rettighetsType = null,
                ),
                underveisperiode(
                    periode = Periode(virkningstidspunkt.plusDays(15), virkningstidspunkt.plusYears(1)),
                    utfall = Utfall.OPPFYLT,
                    rettighetsType = RettighetsType.BISTANDSBEHOV
                ),
            )

            val resultatFørstegangsbehandling =
                brevUtlederService.utledBehovForMeldingOmVedtak(førstegangsbehandling.id, rettighetsperiode)
            val resultatAndreBehandling =
                brevUtlederService.utledBehovForMeldingOmVedtak(revurdering.id, rettighetsperiode)

            assertIs<AvslagBrev.Avslag>(resultatFørstegangsbehandling, "første behandling gir avslag")
            assertIs<Innvilgelse>(resultatAndreBehandling, "revurdering er innvilgelse")
        }

        @Test
        fun `gir ikke datoer for refusjonskrav når utbetaling ikke skal holdes tilbake`() {
            val behandling = gittBehandling(TypeBehandling.Førstegangsbehandling)
            gittTjenestepensjon(behandling.id)
            gittUnderveisGrunnlag(
                behandling.id,
                underveisperiode(
                    periode = Periode(virkningstidspunkt, virkningstidspunkt.plusYears(1)),
                    utfall = Utfall.OPPFYLT,
                    rettighetsType = RettighetsType.BISTANDSBEHOV,
                ),
            )
            gittTjenestepensjonRefusjonskravVurdering(behandling.sakId, behandling.id)
            val resultat = brevUtlederService.utledBehovForMeldingOmVedtak(
                behandling.id,
                Periode(virkningstidspunkt, virkningstidspunkt.plusYears(1))
            )

            assertIs<Innvilgelse>(resultat, "brevbehov er av type Innvilgelse")
            assertThat(resultat.forholdTilAndreYtelser?.refusjonskravTjenestepensjon?.skalEtterbetalingHoldesIgjen).isFalse
            assertNull(resultat.forholdTilAndreYtelser?.refusjonskravTjenestepensjon?.fraOgMed)
            assertNull(resultat.forholdTilAndreYtelser?.refusjonskravTjenestepensjon?.tilOgMed)
        }

        @Test
        fun `fra og med dato er lik virkningstidspunkt`() {
            val virkningstidspunktet = 5 september 2026
            val behandling = gittBehandling(
                typeBehandling = TypeBehandling.Førstegangsbehandling,
                virkningstidspunkt = virkningstidspunktet,
                vedtakstidspunkt = virkningstidspunktet.plusDays(8).atStartOfDay()
            )
            val kravdato = 14 juni 2026
            gittTjenestepensjon(behandling.id, kravdato)
            gittUnderveisGrunnlag(
                behandling.id,
                underveisperiode(
                    periode = Periode(virkningstidspunktet, virkningstidspunktet.plusDays(8)),
                    utfall = Utfall.OPPFYLT,
                    rettighetsType = RettighetsType.BISTANDSBEHOV,
                ),
            )
            gittTjenestepensjonRefusjonskravVurdering(
                sakId = behandling.sakId,
                behandlingId = behandling.id,
                harKrav = true,
                fom = kravdato, // vurderingen lagrer ned kravdato
                tom = null, // og setter ikke tom
            )
            val resultat = brevUtlederService.utledBehovForMeldingOmVedtak(
                behandling.id,
                Periode(virkningstidspunktet, virkningstidspunktet.plusDays(8))
            )

            assertIs<Innvilgelse>(resultat, "brevbehov er av type Innvilgelse")
            assertThat(resultat.forholdTilAndreYtelser?.refusjonskravTjenestepensjon?.skalEtterbetalingHoldesIgjen).isTrue
            assertNotEquals(kravdato, resultat.forholdTilAndreYtelser?.refusjonskravTjenestepensjon?.fraOgMed)
            assertEquals(virkningstidspunktet, resultat.forholdTilAndreYtelser?.refusjonskravTjenestepensjon?.fraOgMed)
        }

        @Test
        fun `til og med dato er lik vedtakstidspunkt - 1 dag`() {
            val virkningstidspunktet = 5 september 2026
            val vedtakstidspunkt = virkningstidspunktet.plusDays(8)
            val behandling = gittBehandling(
                TypeBehandling.Førstegangsbehandling,
                virkningstidspunkt = virkningstidspunktet,
                vedtakstidspunkt = vedtakstidspunkt.atStartOfDay()
            )
            val kravdato = 14 juni 2026
            gittTjenestepensjon(behandling.id, kravdato)
            gittUnderveisGrunnlag(
                behandling.id,
                underveisperiode(
                    periode = Periode(virkningstidspunktet, virkningstidspunktet.plusDays(8)),
                    utfall = Utfall.OPPFYLT,
                    rettighetsType = RettighetsType.BISTANDSBEHOV,
                ),
            )
            gittTjenestepensjonRefusjonskravVurdering(
                sakId = behandling.sakId,
                behandlingId = behandling.id,
                harKrav = true,
                fom = kravdato, // vurderingen lagrer ned kravdato
                tom = null, // og setter ikke tom
            )
            val resultat = brevUtlederService.utledBehovForMeldingOmVedtak(
                behandling.id,
                Periode(virkningstidspunktet, virkningstidspunktet.plusDays(8))
            )

            assertIs<Innvilgelse>(resultat, "brevbehov er av type Innvilgelse")
            assertEquals(
                vedtakstidspunkt.minusDays(1),
                resultat.forholdTilAndreYtelser?.refusjonskravTjenestepensjon?.tilOgMed
            )
        }

        @Test
        fun `tilOgMed er alltid lik eller senere enn fraOgMed`() {
            // dette betyr egentlig at det ikke er noe å holde tilbake, men tester på det uansett
            val virkningstidspunktet = 5 september 2026
            val vedtakstidspunkt = virkningstidspunktet
            val behandling = gittBehandling(
                TypeBehandling.Førstegangsbehandling,
                virkningstidspunkt = virkningstidspunktet,
                vedtakstidspunkt = vedtakstidspunkt.atStartOfDay()
            )
            val kravdato = 14 juni 2026
            gittTjenestepensjon(behandling.id, kravdato)
            gittUnderveisGrunnlag(
                behandling.id,
                underveisperiode(
                    periode = Periode(virkningstidspunktet, virkningstidspunktet.plusYears(1)),
                    utfall = Utfall.OPPFYLT,
                    rettighetsType = RettighetsType.BISTANDSBEHOV,
                ),
            )
            gittTjenestepensjonRefusjonskravVurdering(
                sakId = behandling.sakId,
                behandlingId = behandling.id,
                harKrav = true,
                fom = kravdato, // vurderingen lagrer ned kravdato
                tom = null, // og setter ikke tom
            )
            val resultat = brevUtlederService.utledBehovForMeldingOmVedtak(
                behandling.id,
                Periode(virkningstidspunktet, virkningstidspunktet.plusYears(1))
            )

            assertIs<Innvilgelse>(resultat, "brevbehov er av type Innvilgelse")
            assertThat(resultat.forholdTilAndreYtelser?.refusjonskravTjenestepensjon?.tilOgMed).isAfterOrEqualTo(
                resultat.forholdTilAndreYtelser?.refusjonskravTjenestepensjon?.fraOgMed
            )
        }

        @Test
        fun `tilOgMed går ikke utover innvilget periode`() {
            val virkningstidspunktet = 1 juni 2026
            val vedtakstidspunkt = 16 oktober 2026
            val mnd_bruker_fyller_67 = 31 august 2026
            val behandling = gittBehandling(
                TypeBehandling.Førstegangsbehandling,
                virkningstidspunkt = virkningstidspunktet,
                vedtakstidspunkt = vedtakstidspunkt.atStartOfDay()
            )
            val kravdato = 14 juni 2026
            gittTjenestepensjon(behandling.id, kravdato)
            gittUnderveisGrunnlag(
                behandling.id,
                underveisperiode(
                    periode = Periode(virkningstidspunktet, mnd_bruker_fyller_67),
                    utfall = Utfall.OPPFYLT,
                    rettighetsType = RettighetsType.BISTANDSBEHOV,
                ),
                underveisperiode(
                    periode = Periode(mnd_bruker_fyller_67.plusDays(1), LocalDate.MAX),
                    utfall = Utfall.IKKE_OPPFYLT,
                    rettighetsType = RettighetsType.BISTANDSBEHOV
                )
            )
            gittTjenestepensjonRefusjonskravVurdering(
                sakId = behandling.sakId,
                behandlingId = behandling.id,
                harKrav = true,
                fom = kravdato, // vurderingen lagrer ned kravdato
                tom = null, // og setter ikke tom
            )
            val resultat = brevUtlederService.utledBehovForMeldingOmVedtak(
                behandling.id,
                Periode(virkningstidspunktet, mnd_bruker_fyller_67)
            )

            assertIs<Innvilgelse>(resultat, "brevbehov er av type Innvilgelse")
            assertThat(resultat.forholdTilAndreYtelser?.refusjonskravTjenestepensjon?.tilOgMed).isEqualTo(
                mnd_bruker_fyller_67
            )
        }

    }

    @ParameterizedTest
    @MethodSource("tjenestepensjonPerioder")
    fun `TP-tekst krever overlapp med innvilget AAP også uten refusjonsvurdering`(
        tpFom: LocalDate?,
        tpTom: LocalDate?,
        forventerTPTekst: Boolean,
    ) {
        val behandling = gittBehandling()
        gittUnderveisGrunnlag(
            behandling.id,
            underveisperiode(
                Periode(1 januar 2025, 10 januar 2025),
                RettighetsType.BISTANDSBEHOV,
                Utfall.OPPFYLT,
            ),
            underveisperiode(
                Periode(11 januar 2025, 20 januar 2025),
                null,
                Utfall.IKKE_OPPFYLT,
            ),
            underveisperiode(
                Periode(21 januar 2025, 31 januar 2025),
                RettighetsType.BISTANDSBEHOV,
                Utfall.OPPFYLT,
            ),
        )
        if (tpFom != null) {
            gittTjenestepensjon(behandling.id, tpFom, tpTom)
        }

        val resultat = brevUtlederService.utledBehovForMeldingOmVedtak(
            behandling.id,
            Periode(1 januar 2025, 31 januar 2025)
        )

        assertIs<Innvilgelse>(resultat)
        val tp = resultat.forholdTilAndreYtelser?.refusjonskravTjenestepensjon
        if (forventerTPTekst) {
            assertNotNull(tp)
            assertThat(tp.skalEtterbetalingHoldesIgjen).isFalse
            assertNull(tp.fraOgMed)
            assertNull(tp.tilOgMed)
        } else {
            assertNull(tp)
        }
    }

    @Test
    fun `refusjonsvurdering gir ikke TP-tekst uten overlapp med innvilget AAP`() {
        val behandling = gittBehandling()
        gittUnderveisGrunnlag(
            behandling.id,
            underveisperiode(
                Periode(1 januar 2025, 31 januar 2025),
                RettighetsType.BISTANDSBEHOV,
                Utfall.OPPFYLT,
            ),
        )
        gittTjenestepensjon(behandling.id, 1 februar 2025)
        gittTjenestepensjonRefusjonskravVurdering(behandling.sakId, behandling.id, harKrav = true)

        val resultat = brevUtlederService.utledBehovForMeldingOmVedtak(
            behandling.id,
            Periode(1 januar 2025, 31 januar 2025)
        )

        assertIs<Innvilgelse>(resultat)
        assertNull(resultat.forholdTilAndreYtelser?.refusjonskravTjenestepensjon)
    }

    @Test
    fun `utleder refusjonsperiode for NAV-kontor i innvilgelsesbrev`() {
        val virkningstidspunkt = 5 september 2026
        val vedtaksdato = virkningstidspunkt.plusDays(8)
        val behandling = gittBehandling(
            typeBehandling = TypeBehandling.Førstegangsbehandling,
            virkningstidspunkt = virkningstidspunkt,
            vedtakstidspunkt = vedtaksdato.atStartOfDay(),
        )
        gittUnderveisGrunnlag(
            behandling.id,
            underveisperiode(
                periode = Periode(virkningstidspunkt, virkningstidspunkt.plusDays(8)),
                utfall = Utfall.OPPFYLT,
                rettighetsType = RettighetsType.BISTANDSBEHOV,
            ),
        )
        refusjonkravRepository.lagre(
            behandling.sakId,
            behandling.id,
            listOf(
                RefusjonkravVurdering(
                    harKrav = true,
                    navKontor = "Nav Løten",
                    vurdertAv = Bruker("saksbehandler"),
                ),
            ),
        )

        val resultat = brevUtlederService.utledBehovForMeldingOmVedtak(
            behandling.id,
            Periode(virkningstidspunkt, vedtaksdato)
        )

        assertIs<Innvilgelse>(resultat)
        assertThat(resultat.forholdTilAndreYtelser?.refusjonskravNavKontor?.fraOgMed)
            .isEqualTo(virkningstidspunkt)
        assertThat(resultat.forholdTilAndreYtelser?.refusjonskravNavKontor?.tilOgMed)
            .isEqualTo(vedtaksdato.minusDays(1))
    }

    @Test
    fun `utleder ikke refusjonsperiode for NAV-kontor uten etterbetaling`() {
        val virkningstidspunkt = 5 september 2026
        val behandling = gittBehandling(
            typeBehandling = TypeBehandling.Førstegangsbehandling,
            virkningstidspunkt = virkningstidspunkt,
            vedtakstidspunkt = virkningstidspunkt.atStartOfDay(),
        )
        gittUnderveisGrunnlag(
            behandling.id,
            underveisperiode(
                periode = Periode(virkningstidspunkt, virkningstidspunkt.plusYears(1)),
                utfall = Utfall.OPPFYLT,
                rettighetsType = RettighetsType.BISTANDSBEHOV,
            ),
        )
        refusjonkravRepository.lagre(
            behandling.sakId,
            behandling.id,
            listOf(
                RefusjonkravVurdering(
                    harKrav = true,
                    navKontor = "Nav Løten",
                    vurdertAv = Bruker("saksbehandler"),
                ),
            ),
        )

        val resultat = brevUtlederService.utledBehovForMeldingOmVedtak(
            behandling.id,
            Periode(virkningstidspunkt, virkningstidspunkt.plusYears(1))
        )

        assertIs<Innvilgelse>(resultat)
        assertThat(resultat.forholdTilAndreYtelser?.refusjonskravNavKontor).isNull()
    }

    @Test
    fun `førstegangsbehandling med kun 11-18 perioder skal gi V2 uten ordinær AAP`() {
        val kravdatoUføretrygd = 20 februar 2023
        val behandling = gittBehandling(TypeBehandling.Førstegangsbehandling)
        val førsteDagMedYtelse = 1 januar 2025
        val sisteDagMedYtelse = 31 august 2025

        gittUnderveisGrunnlag(
            behandling.id,
            underveisperiode(
                periode = Periode(førsteDagMedYtelse, sisteDagMedYtelse),
                rettighetsType = RettighetsType.VURDERES_FOR_UFØRETRYGD,
                utfall = Utfall.OPPFYLT,
            ),
        )

        overgangUføreRepository.lagre(
            behandling.id,
            listOf(
                OvergangUføreVurdering(
                    begrunnelse = "Begrunnelse",
                    brukerHarSøktOmUføretrygd = true,
                    brukerHarFåttVedtakOmUføretrygd = UføreSøknadVedtakResultat.NEI,
                    brukerRettPåAAP = true,
                    fom = kravdatoUføretrygd,
                    tom = sisteDagMedYtelse,
                    vurdertAv = Bruker("Veileder"),
                    vurdertIBehandling = behandling.id,
                    opprettet = Instant.now(),
                )
            )
        )

        val resultat = brevUtlederService.utledBehovForMeldingOmVedtak(
            behandling.id,
            Periode(førsteDagMedYtelse, sisteDagMedYtelse)
        )

        assertIs<VurderesForUføretrygdV2>(resultat)
        assertNull(resultat.ordinærAAP)
        assertThat(resultat.harPeriodeMed11_6).isFalse()
        assertThat(resultat.harPeriodeMed11_18).isTrue()
        assertThat(resultat.harBådeOrdinærAapOgUføretrygd).isFalse()
    }

    @ParameterizedTest
    @EnumSource(value = Utfall::class, names = ["OPPFYLT", "IKKE_OPPFYLT"])
    fun `bare innvilgede perioder med ordinær AAP teller som flere AAP-typer`(ordinærtUtfall: Utfall) {
        val behandling = gittBehandling(TypeBehandling.Førstegangsbehandling)
        gittUnderveisGrunnlag(
            behandling.id,
            underveisperiode(
                periode = Periode(1 januar 2025, 31 januar 2025),
                rettighetsType = RettighetsType.BISTANDSBEHOV,
                utfall = ordinærtUtfall,
            ),
            underveisperiode(
                periode = Periode(1 februar 2025, 31 august 2025),
                rettighetsType = RettighetsType.VURDERES_FOR_UFØRETRYGD,
                utfall = Utfall.OPPFYLT,
            ),
        )

        val kravdatoUføretrygd = 20 februar 2023
        overgangUføreRepository.lagre(
            behandling.id,
            listOf(
                OvergangUføreVurdering(
                    begrunnelse = "test",
                    brukerHarSøktOmUføretrygd = true,
                    brukerHarFåttVedtakOmUføretrygd = UføreSøknadVedtakResultat.NEI,
                    brukerRettPåAAP = true,
                    fom = kravdatoUføretrygd,
                    tom = 31 august 2025,
                    vurdertAv = Bruker("meg"),
                    vurdertIBehandling = behandling.id,
                    opprettet = Instant.now(),
                )
            )
        )

        val resultat = brevUtlederService.utledBehovForMeldingOmVedtak(
            behandling.id,
            Periode(1 januar 2025, 31 august 2025)
        )

        assertIs<VurderesForUføretrygdV2>(resultat)
        assertThat(resultat.harPeriodeMed11_6).isEqualTo(ordinærtUtfall == Utfall.OPPFYLT)
        assertThat(resultat.harPeriodeMed11_18).isTrue()
        assertThat(resultat.harBådeOrdinærAapOgUføretrygd).isEqualTo(ordinærtUtfall == Utfall.OPPFYLT)
    }


    @Nested
    inner class TestGruppe_AvslagBrev {

        @RestoreSystemProperties
        @ParameterizedTest
        @MethodSource("no.nav.aap.behandlingsflyt.behandling.brev.BrevUtlederServiceTest#revurderingAvslagsbrev")
        fun `velger sykdomsavslagsbrev etter tidligere avslag uavhengig av ny søknad`(
            vurderingsbehov: Vurderingsbehov,
            haddeRettTilAAP: Boolean,
            vilkårtype: Vilkårtype,
            avslagsårsak: Avslagsårsak,
            forventetBrevtype: TypeBrev,
        ) {
            val førstegangsbehandling = gittBehandling()
            gittUnderveisGrunnlag(
                førstegangsbehandling.id,
                underveisperiode(
                    periode = Periode(1 januar 2025, 31 desember 2025),
                    rettighetsType = if (haddeRettTilAAP) RettighetsType.BISTANDSBEHOV else null,
                    utfall = if (haddeRettTilAAP) Utfall.OPPFYLT else Utfall.IKKE_OPPFYLT,
                ),
            )
            val revurdering = gittBehandling(
                forrigeBehandlingId = førstegangsbehandling.id,
                sakId = førstegangsbehandling.sakId,
                årsakTilOpprettelse = if (vurderingsbehov == Vurderingsbehov.MOTTATT_SØKNAD) {
                    ÅrsakTilOpprettelse.SØKNAD
                } else {
                    ÅrsakTilOpprettelse.MANUELL_OPPRETTELSE
                },
                vurderingsbehov = listOf(vurderingsbehov),
            )
            gittUnderveisgrunnlagAvslag(revurdering.id)
            sykdomsvurderingForBrevRepository.lagre(revurdering.id, sykdomsvurderingForBrevGrunnlag())
            lagreSykdomsvurderinger(revurdering.id, sykdomUtenSykdomEllerSkade(revurdering.id))
            repositoryProvider.provide<VilkårsresultatRepository>().lagre(
                revurdering.id,
                Vilkårsresultat(
                    vilkår = listOf(
                        Vilkår(
                            type = vilkårtype,
                            vilkårsperioder = setOf(
                                Vilkårsperiode(
                                    periode = Periode(1 januar 2025, 31 desember 2025),
                                    utfall = Utfall.IKKE_OPPFYLT,
                                    begrunnelse = "Vilkåret er ikke oppfylt",
                                    avslagsårsak = avslagsårsak,
                                ),
                            ),
                        ),
                    ),
                ),
            )
            løsAvklaringsbehov(revurdering, Definisjon.AVKLAR_SYKDOM, Definisjon.KVALITETSSIKRING)

            val resultat = brevUtlederService.utledBehovForMeldingOmVedtak(revurdering.id, rettighetsperiode)

            assertNotNull(resultat)
            assertEquals(forventetBrevtype, resultat.typeBrev)
            if (forventetBrevtype == TypeBrev.VEDTAK_AVSLAG_11_5) {
                assertIs<AvslagBrev.AvslagSykdomsvilkåret>(resultat)
                assertEquals("Vurdering av sykdom", resultat.sykdomsvurdering)
            }
        }

        @Test
        fun `student med potensielt oppfylt sykdomsvilkår gir generelt avslagsbrev`() {
            val behandling = gittBehandling(TypeBehandling.Førstegangsbehandling)
            gittUnderveisgrunnlagAvslag(behandling.id)
            sykdomsvurderingForBrevRepository.lagre(behandling.id, sykdomsvurderingForBrevGrunnlag())
            lagreSykdomsvurderinger(
                behandling.id,
                sykdomsavslag(
                    behandling.id,
                    harNedsattArbeidsevne = ArbeidsevneNedsattValg.NEI_MEN_STUDENT
                )
            )
            repositoryProvider.provide<StudentRepository>().lagre(
                behandling.id,
                setOf(
                    StudentVurdering(
                        fom = 1 januar 2025,
                        begrunnelse = "Studentvurdering",
                        harAvbruttStudie = false,
                        godkjentStudieAvLånekassen = null,
                        avbruttPgaSykdomEllerSkade = null,
                        harBehovForBehandling = null,
                        avbruttStudieDato = null,
                        avbruddMerEnn6Måneder = null,
                        vurdertAv = Bruker("Veileder"),
                        vurdertIBehandling = behandling.id,
                    ),
                ),
            )
            val periode = Periode(1 januar 2025, 31 desember 2025)
            repositoryProvider.provide<VilkårsresultatRepository>().lagre(
                behandling.id,
                Vilkårsresultat(
                    vilkår = listOf(
                        vilkårAvslag(Vilkårtype.SYKDOMSVILKÅRET, Avslagsårsak.IKKE_NOK_REDUSERT_ARBEIDSEVNE, periode),
                    ),
                ),
            )
            løsAvklaringsbehov(
                behandling,
                Definisjon.AVKLAR_SYKDOM,
                Definisjon.KVALITETSSIKRING,
                Definisjon.AVKLAR_STUDENT_V2,
                Definisjon.FORESLÅ_VEDTAK
            )

            val resultat = brevUtlederService.utledBehovForMeldingOmVedtak(behandling.id, rettighetsperiode)

            assertIs<AvslagBrev.Avslag>(resultat)
            assertEquals(TypeBrev.VEDTAK_AVSLAG, resultat.typeBrev)
            assertEquals(Avslagsårsak.IKKE_NOK_REDUSERT_ARBEIDSEVNE, resultat.avslagsårsak)
            assertEquals(setOf(Avslagsårsak.IKKE_NOK_REDUSERT_ARBEIDSEVNE), resultat.avslagsårsaker)
            assertEquals("Vurdering av sykdom", resultat.sykdomsvurdering)
        }

        @Test
        fun `yrkesskade med potensielt oppfylt sykdomsvilkår gir generelt avslagsbrev`() {
            val behandling = gittBehandling(TypeBehandling.Førstegangsbehandling)
            gittUnderveisgrunnlagAvslag(behandling.id)
            sykdomsvurderingForBrevRepository.lagre(behandling.id, sykdomsvurderingForBrevGrunnlag())
            sykdomRepository.lagre(
                behandling.id,
                Yrkesskadevurdering(
                    begrunnelse = "Ingen årsakssammenheng",
                    relevanteSaker = emptyList(),
                    erÅrsakssammenheng = false,
                    andelAvNedsettelsen = Prosent(0),
                    vurdertAv = Bruker("Veileder"),
                    vurdertTidspunkt = LocalDateTime.now() // nødvendig pga. in-memory repo som ikke setter default
                ),
            )
            lagreSykdomsvurderinger(
                behandling.id,
                sykdomsavslag(
                    behandling.id,
                    erNedsettelseIArbeidsevneMerEnnHalvparten = false,
                    erNedsettelseIArbeidsevneMerEnnYrkesskadeGrense = true
                )
            )
            repositoryProvider.provide<VilkårsresultatRepository>().lagre(
                behandling.id,
                Vilkårsresultat(
                    vilkår = listOf(
                        vilkårAvslag(
                            Vilkårtype.SYKDOMSVILKÅRET,
                            Avslagsårsak.IKKE_NOK_REDUSERT_ARBEIDSEVNE,
                        ),
                    ),
                ),
            )
            løsAvklaringsbehov(
                behandling,
                Definisjon.AVKLAR_SYKDOM,
                Definisjon.KVALITETSSIKRING,
                Definisjon.AVKLAR_YRKESSKADE,
                Definisjon.FORESLÅ_VEDTAK
            )

            val resultat = brevUtlederService.utledBehovForMeldingOmVedtak(behandling.id, rettighetsperiode)

            assertIs<AvslagBrev.Avslag>(resultat)
            assertEquals(TypeBrev.VEDTAK_AVSLAG, resultat.typeBrev)
            assertEquals(Avslagsårsak.IKKE_NOK_REDUSERT_ARBEIDSEVNE, resultat.avslagsårsak)
            assertEquals(setOf(Avslagsårsak.IKKE_NOK_REDUSERT_ARBEIDSEVNE), resultat.avslagsårsaker)
            assertEquals("Vurdering av sykdom", resultat.sykdomsvurdering)
        }

        @Test
        fun `sykdomsavslag i hele perioden gir 11-5-brev selv om kvalitetssikring er siste avklaringsbehov`() {
            val behandling = gittBehandling(TypeBehandling.Førstegangsbehandling)
            gittUnderveisgrunnlagAvslag(behandling.id)
            sykdomsvurderingForBrevRepository.lagre(behandling.id, sykdomsvurderingForBrevGrunnlag())
            lagreSykdomsvurderinger(behandling.id, sykdomsavslag(behandling.id))
            repositoryProvider.provide<VilkårsresultatRepository>().lagre(
                behandling.id,
                Vilkårsresultat(
                    vilkår = listOf(
                        vilkårAvslag(
                            Vilkårtype.SYKDOMSVILKÅRET,
                            Avslagsårsak.IKKE_NOK_REDUSERT_ARBEIDSEVNE,
                        ),
                    ),
                ),
            )
            løsAvklaringsbehov(
                behandling,
                Definisjon.AVKLAR_SYKDOM,
                Definisjon.SKRIV_SYKDOMSVURDERING_BREV,
                Definisjon.KVALITETSSIKRING
            )

            val resultat = brevUtlederService.utledBehovForMeldingOmVedtak(behandling.id, rettighetsperiode)

            assertIs<AvslagBrev.AvslagSykdomsvilkåret>(resultat)
            assertEquals(TypeBrev.VEDTAK_AVSLAG_11_5, resultat.typeBrev)
            assertEquals("Vurdering av sykdom", resultat.sykdomsvurdering)
        }

        @ParameterizedTest
        @EnumSource(
            value = Definisjon::class,
            names = ["AVKLAR_SAMORDNING_GRADERING", "AVKLAR_SAMORDNING_UFØRE", "SAMORDNING_ANDRE_STATLIGE_YTELSER"]
        )
        fun `siste samordningsbehov endrer ikke 11-5-brev ved sykdomsavslag i hele perioden`(
            samordningsbehov: Definisjon
        ) {
            val behandling = gittBehandling(TypeBehandling.Førstegangsbehandling)
            gittUnderveisgrunnlagAvslag(behandling.id)
            sykdomsvurderingForBrevRepository.lagre(behandling.id, sykdomsvurderingForBrevGrunnlag())
            lagreSykdomsvurderinger(behandling.id, sykdomsavslag(behandling.id))
            repositoryProvider.provide<VilkårsresultatRepository>().lagre(
                behandling.id,
                Vilkårsresultat(
                    vilkår = listOf(
                        vilkårAvslag(Vilkårtype.SYKDOMSVILKÅRET, Avslagsårsak.IKKE_NOK_REDUSERT_ARBEIDSEVNE),
                        vilkårAvslag(Vilkårtype.SAMORDNING, Avslagsårsak.ANNEN_FULL_YTELSE)
                    )
                )
            )
            løsAvklaringsbehov(
                behandling,
                Definisjon.AVKLAR_SYKDOM,
                Definisjon.KVALITETSSIKRING,
                samordningsbehov,
                Definisjon.FORESLÅ_VEDTAK
            )

            val resultat = brevUtlederService.utledBehovForMeldingOmVedtak(behandling.id, rettighetsperiode)

            assertIs<AvslagBrev.AvslagSykdomsvilkåret>(resultat)
        }

        @Test
        fun `sykdomsavslag i hele perioden gir 11-5-brev også uten kvalitetssikring`() {
            val behandling = gittBehandling(TypeBehandling.Førstegangsbehandling)
            gittUnderveisgrunnlagAvslag(behandling.id)
            sykdomsvurderingForBrevRepository.lagre(behandling.id, sykdomsvurderingForBrevGrunnlag())
            lagreSykdomsvurderinger(behandling.id, sykdomsavslag(behandling.id))
            repositoryProvider.provide<VilkårsresultatRepository>().lagre(
                behandling.id,
                Vilkårsresultat(
                    vilkår = listOf(
                        vilkårAvslag(Vilkårtype.SYKDOMSVILKÅRET, Avslagsårsak.IKKE_NOK_REDUSERT_ARBEIDSEVNE)
                    )
                )
            )
            løsAvklaringsbehov(behandling, Definisjon.AVKLAR_SYKDOM)

            val resultat = brevUtlederService.utledBehovForMeldingOmVedtak(behandling.id, rettighetsperiode)

            assertIs<AvslagBrev.AvslagSykdomsvilkåret>(resultat)
        }

        @Test
        fun `bare del av rettighetsperioden med sykdomsavslag gir generelt avslagsbrev`() {
            val behandling = gittBehandling(TypeBehandling.Førstegangsbehandling)
            gittUnderveisgrunnlagAvslag(behandling.id)
            sykdomsvurderingForBrevRepository.lagre(behandling.id, sykdomsvurderingForBrevGrunnlag())
            lagreSykdomsvurderinger(
                behandling.id,
                sykdomsavslag(behandling.id, til = 30 juni 2025)
            )
            lagreAvslagPåSykdomsvilkåret(behandling.id)
            løsAvklaringsbehov(behandling, Definisjon.AVKLAR_SYKDOM, Definisjon.KVALITETSSIKRING)

            val resultat = brevUtlederService.utledBehovForMeldingOmVedtak(behandling.id, rettighetsperiode)

            assertIs<AvslagBrev.Avslag>(resultat)
            assertEquals(TypeBrev.VEDTAK_AVSLAG, resultat.typeBrev)
        }

        @Test
        fun `hull mellom sykdomsavslagsperioder gir generelt avslagsbrev`() {
            val behandling = gittBehandling(TypeBehandling.Førstegangsbehandling)
            gittUnderveisgrunnlagAvslag(behandling.id)
            sykdomsvurderingForBrevRepository.lagre(behandling.id, sykdomsvurderingForBrevGrunnlag())
            lagreSykdomsvurderinger(
                behandling.id,
                sykdomsavslag(behandling.id, til = 30 april 2025),
                sykdomsavslag(behandling.id, fra = 2 mai 2025)
            )
            lagreAvslagPåSykdomsvilkåret(behandling.id)
            løsAvklaringsbehov(behandling, Definisjon.AVKLAR_SYKDOM, Definisjon.KVALITETSSIKRING)

            val resultat = brevUtlederService.utledBehovForMeldingOmVedtak(behandling.id, rettighetsperiode)

            assertIs<AvslagBrev.Avslag>(resultat)
            assertEquals(TypeBrev.VEDTAK_AVSLAG, resultat.typeBrev)
        }

        @Test
        fun `oppfylt sykdom i del av rettighetsperioden gir generelt avslagsbrev`() {
            val behandling = gittBehandling(TypeBehandling.Førstegangsbehandling)
            gittUnderveisgrunnlagAvslag(behandling.id)
            sykdomsvurderingForBrevRepository.lagre(behandling.id, sykdomsvurderingForBrevGrunnlag())
            lagreSykdomsvurderinger(
                behandling.id,
                sykdomsavslag(behandling.id, til = 30 juni 2025),
                sykdomOppfylt(behandling.id, fra = 1 juli 2025)
            )
            lagreAvslagPåSykdomsvilkåret(behandling.id)
            løsAvklaringsbehov(behandling, Definisjon.AVKLAR_SYKDOM, Definisjon.KVALITETSSIKRING)

            val resultat = brevUtlederService.utledBehovForMeldingOmVedtak(behandling.id, rettighetsperiode)

            assertIs<AvslagBrev.Avslag>(resultat)
            assertEquals(TypeBrev.VEDTAK_AVSLAG, resultat.typeBrev)
        }

        @Test
        fun `sykepengeerstatning gir ikke automatisk sykdomsavslagsbrev`() {
            val behandling = gittBehandling(TypeBehandling.Førstegangsbehandling)
            gittUnderveisgrunnlagAvslag(behandling.id)
            sykdomsvurderingForBrevRepository.lagre(behandling.id, sykdomsvurderingForBrevGrunnlag())
            lagreSykdomsvurderinger(
                behandling.id,
                sykdomsavslag(
                    behandling.id,
                    harNedsattArbeidsevne = ArbeidsevneNedsattValg.JA_FORBIGÅENDE_PROBLEMER,
                    erNedsettelseIArbeidsevneMerEnnHalvparten = true
                )
            )
            lagreAvslagPåSykdomsvilkåret(behandling.id)
            løsAvklaringsbehov(behandling, Definisjon.AVKLAR_SYKDOM, Definisjon.KVALITETSSIKRING)

            val resultat = brevUtlederService.utledBehovForMeldingOmVedtak(behandling.id, rettighetsperiode)

            assertIs<AvslagBrev.Avslag>(resultat)
            assertEquals(TypeBrev.VEDTAK_AVSLAG, resultat.typeBrev)
        }

        @Test
        fun `kvalitetssikring alene gir ikke automatisk sykdomsavslagsbrev`() {
            val behandling = gittBehandling(TypeBehandling.Førstegangsbehandling)
            gittUnderveisgrunnlagAvslag(behandling.id)
            sykdomsvurderingForBrevRepository.lagre(behandling.id, sykdomsvurderingForBrevGrunnlag())
            lagreSykdomsvurderinger(behandling.id)
            lagreAvslagPåSykdomsvilkåret(behandling.id)
            løsAvklaringsbehov(behandling, Definisjon.AVKLAR_SYKDOM, Definisjon.KVALITETSSIKRING)

            val resultat = brevUtlederService.utledBehovForMeldingOmVedtak(behandling.id, rettighetsperiode)

            assertIs<AvslagBrev.Avslag>(resultat)
            assertEquals(TypeBrev.VEDTAK_AVSLAG, resultat.typeBrev)
        }

        @Test
        fun `skal hente ut sykdomsvurdering ved avslag`() {
            val behandling = gittBehandling(TypeBehandling.Førstegangsbehandling)
            gittUnderveisgrunnlagAvslag(behandling.id)
            sykdomsvurderingForBrevRepository.lagre(behandling.id, sykdomsvurderingForBrevGrunnlag())

            val resultat = brevUtlederService.utledBehovForMeldingOmVedtak(behandling.id, rettighetsperiode)

            assertIs<AvslagBrev.Avslag>(resultat, "brevbehov er av type Avslag")
            assertEquals("Vurdering av sykdom", resultat.sykdomsvurdering)
        }

        @Test
        fun `faktagrunnlag for sykdomsvurdering settes til null hvis det ikke finnes`() {
            val behandling = gittBehandling(TypeBehandling.Førstegangsbehandling)
            gittUnderveisgrunnlagAvslag(behandling.id)
            lagreSykdomsvurderinger(behandling.id, sykdomsavslag(behandling.id))
            lagreAvslagPåSykdomsvilkåret(behandling.id)

            val resultat = brevUtlederService.utledBehovForMeldingOmVedtak(behandling.id, rettighetsperiode)

            assertIs<AvslagBrev.Avslag>(resultat, "brevbehov er av type Avslag")
            assertEquals(null, resultat.sykdomsvurdering)
        }

        private fun lagreSykdomsvurderinger(behandlingId: BehandlingId, vararg vurderinger: Sykdomsvurdering) {
            sykdomRepository.lagre(behandlingId, vurderinger.toList())
        }

        private fun sykdomsavslag(
            behandlingId: BehandlingId,
            fra: LocalDate = 1 januar 2025,
            til: LocalDate? = 31 desember 2025,
            harNedsattArbeidsevne: ArbeidsevneNedsattValg = ArbeidsevneNedsattValg.JA,
            erSkadeSykdomEllerLyteVesentligdel: Boolean? =
                harNedsattArbeidsevne != ArbeidsevneNedsattValg.NEI_MEN_STUDENT,
            erNedsettelseIArbeidsevneMerEnnHalvparten: Boolean? = false,
            erNedsettelseIArbeidsevneMerEnnYrkesskadeGrense: Boolean? = false,
        ) = Sykdomsvurdering(
            begrunnelse = "Sykdomsvurdering",
            vurderingenGjelderFra = fra,
            vurderingenGjelderTil = til,
            harSkadeSykdomEllerLyte = true,
            erSkadeSykdomEllerLyteVesentligdel = erSkadeSykdomEllerLyteVesentligdel,
            erNedsettelseIArbeidsevneMerEnnHalvparten = erNedsettelseIArbeidsevneMerEnnHalvparten,
            erNedsettelseIArbeidsevneMerEnnYrkesskadeGrense = erNedsettelseIArbeidsevneMerEnnYrkesskadeGrense,
            yrkesskadeBegrunnelse = if (erNedsettelseIArbeidsevneMerEnnYrkesskadeGrense == true) {
                "Oppfylt yrkesskadegrense"
            } else {
                null
            },
            harNedsattArbeidsevne = harNedsattArbeidsevne,
            diagnose = null,
            vurdertAv = Bruker("Veileder"),
            vurdertIBehandling = behandlingId,
            opprettet = Instant.now(),
        )

        private fun sykdomOppfylt(
            behandlingId: BehandlingId,
            fra: LocalDate,
            til: LocalDate = 31 desember 2025,
        ) = sykdomsavslag(
            behandlingId = behandlingId,
            fra = fra,
            til = til,
            erNedsettelseIArbeidsevneMerEnnHalvparten = true,
        )

        private fun sykdomUtenSykdomEllerSkade(behandlingId: BehandlingId) =
            sykdomsavslag(behandlingId).copy(
                harSkadeSykdomEllerLyte = false,
                erSkadeSykdomEllerLyteVesentligdel = null,
                erNedsettelseIArbeidsevneMerEnnHalvparten = null,
                erNedsettelseIArbeidsevneMerEnnYrkesskadeGrense = null,
                harNedsattArbeidsevne = null
            )

        private fun lagreAvslagPåSykdomsvilkåret(behandlingId: BehandlingId) {
            repositoryProvider.provide<VilkårsresultatRepository>().lagre(
                behandlingId,
                Vilkårsresultat(
                    vilkår = listOf(
                        vilkårAvslag(
                            Vilkårtype.SYKDOMSVILKÅRET,
                            Avslagsårsak.IKKE_NOK_REDUSERT_ARBEIDSEVNE
                        )
                    )
                )
            )
        }

        private fun løsAvklaringsbehov(behandling: Behandling, vararg definisjoner: Definisjon) {
            val avklaringsbehovene = repositoryProvider.provide<AvklaringsbehovRepository>()
                .hentAvklaringsbehovene(behandling.id)

            definisjoner.forEach { definisjon ->
                avklaringsbehovene.opprett(
                    definisjon = definisjon,
                    funnetISteg = definisjon.løsesISteg,
                    perioderSomIkkeErTilstrekkeligVurdert = null,
                    perioderVedtaketBehøverVurdering = null,
                    perioderVilkåretErRelevant = null,
                    gradBehov = null
                )
                avklaringsbehovene.løsAvklaringsbehov(definisjon, "Vurdert", Bruker("Z123456"))
            }
        }
    }

    @Nested
    inner class TestGruppe_VedtakAktivitetsplikt {

        @Test
        fun `skal feile ved utleding av brevtype dersom aktivitetsplikt mangler for aktivitetsplikt-behandling`() {
            val aktivitetspliktBehandling = gittBehandling(
                typeBehandling = TypeBehandling.Aktivitetsplikt,
                årsakTilOpprettelse = ÅrsakTilOpprettelse.AKTIVITETSPLIKT,
            )
            assertThrows<IllegalStateException> {
                brevUtlederService.utledBehovForMeldingOmVedtak(aktivitetspliktBehandling.id, rettighetsperiode)
            }
        }

        @Test
        fun `skal utlede brevtype VedtakAktivitetsplikt11_7 når det iverksettes brudd på 11_7`() {
            val aktivitetspliktBehandling = gittBehandling(
                typeBehandling = TypeBehandling.Aktivitetsplikt,
                årsakTilOpprettelse = ÅrsakTilOpprettelse.AKTIVITETSPLIKT,
            )

            aktivitetspliktRepository.lagre(
                aktivitetspliktBehandling.id,
                listOf(aktivitetspliktBrudd(aktivitetspliktBehandling.id))
            )

            assertThat(
                brevUtlederService.utledBehovForMeldingOmVedtak(aktivitetspliktBehandling.id, rettighetsperiode)
            ).isEqualTo(
                VedtakAktivitetsplikt11_7
            )
        }

        @Test
        fun `skal utlede brevtype Aktivitetspliktbrudd når nyeste aktivitetsplikt brudd er stans`() {
            val aktivitetspliktBehandling = gittBehandling(
                typeBehandling = TypeBehandling.Aktivitetsplikt,
                årsakTilOpprettelse = ÅrsakTilOpprettelse.AKTIVITETSPLIKT,
            )

            val gammelBruddDato = LocalDate.now().minusDays(100)
            aktivitetspliktRepository.lagre(
                aktivitetspliktBehandling.id,
                listOf(
                    aktivitetspliktBrudd(BehandlingId(100), fra = gammelBruddDato),
                    aktivitetspliktBrudd(BehandlingId(101), fra = gammelBruddDato.plusDays(1)),
                    aktivitetspliktBruddOppfylt(BehandlingId(102)),
                    aktivitetspliktBrudd(aktivitetspliktBehandling.id)
                )
            )

            assertThat(
                brevUtlederService.utledBehovForMeldingOmVedtak(aktivitetspliktBehandling.id, rettighetsperiode)
            ).isEqualTo(
                VedtakAktivitetsplikt11_7
            )
        }
    }


    @Nested
    inner class TestGruppe_VedtakArbeidsopptrapping11_23_sjetteLedd {

        @Test
        fun `skal utlede brev for § 11-23 sjette ledd ved arbeidsopptrapping på gjeldende behandling og ikke på forrige behandling`() {
            val revurdering = gittBehandling(
                typeBehandling = TypeBehandling.Revurdering,
                vurderingsbehov = listOf(Vurderingsbehov.OVERGANG_ARBEID)
            )
            arbeidsopptrappingRepository.lagre(
                revurdering.id, arbeidsopptrappingGrunnlag(
                    revurdering,
                    1 januar 2024,
                    31 desember 2024
                )
            )
            gittUnderveisGrunnlag(
                revurdering.id,
                underveisperiode(
                    periode = Periode(1 januar 2024, 31 desember 2024),
                    rettighetsType = RettighetsType.ARBEIDSSØKER,
                    utfall = Utfall.OPPFYLT,
                )
            )

            assertThat(
                brevUtlederService.utledBehovForMeldingOmVedtak(
                    revurdering.id,
                    Periode(1 januar 2024, 31 desember 2024)
                )
            )
                .isEqualTo(VedtakArbeidsopptrapping11_23SjetteLedd)
        }

        @Test
        fun `skal ikke utlede brev for § 11-23 sjette ledd ved arbeidsopptrapping på gjeldende behandling i tillegg til forrige behandling`() {
            val revurdering = gittBehandling(
                typeBehandling = TypeBehandling.Revurdering,
                vurderingsbehov = listOf(Vurderingsbehov.OVERGANG_ARBEID)
            )
            arbeidsopptrappingRepository.lagre(
                revurdering.id, arbeidsopptrappingGrunnlag(
                    revurdering,
                    1 januar 2024,
                    31 desember 2024
                )
            )
            arbeidsopptrappingRepository.lagre(
                revurdering.forrigeBehandlingId!!, arbeidsopptrappingGrunnlag(
                    revurdering,
                    1 januar 2023,
                    31 desember 2023
                )
            )
            gittUnderveisGrunnlag(
                revurdering.id,
                underveisperiode(
                    periode = Periode(1 januar 2024, 31 desember 2024),
                    rettighetsType = RettighetsType.ARBEIDSSØKER,
                    utfall = Utfall.OPPFYLT,
                )
            )
            gittUnderveisGrunnlag(
                revurdering.forrigeBehandlingId!!,
                underveisperiode(
                    periode = Periode(1 januar 2023, 31 desember 2023),
                    rettighetsType = RettighetsType.ARBEIDSSØKER,
                    utfall = Utfall.OPPFYLT,
                )
            )

            assertThat(
                brevUtlederService.utledBehovForMeldingOmVedtak(
                    revurdering.id,
                    Periode(1 januar 2024, 31 desember 2024)
                )
            )
                .isNotEqualTo(VedtakArbeidsopptrapping11_23SjetteLedd)
        }
    }

    @Nested
    inner class Klagebrev {
        private val påklagetVedtaksdato = 10 januar 2025
        private val klagedato = 20 januar 2025

        @Test
        fun `klage på avvisningsvedtak henter vedtaksdato fra steghistorikken til påklaget klage`() {
            val behandling = gittKlageMedVurderinger(
                begrunnelseNavKontor = "Avvisningen opprettholdes",
                begrunnelseNay = null
            )
            val påklagetKlage = behandlingRepository.opprettBehandling(
                sakId = behandling.sakId,
                typeBehandling = TypeBehandling.Klage,
                forrigeBehandlingId = null,
                vurderingsbehovOgÅrsak = VurderingsbehovOgÅrsak(
                    vurderingsbehov = listOf(VurderingsbehovMedPeriode(Vurderingsbehov.MOTATT_KLAGE)),
                    årsak = ÅrsakTilOpprettelse.KLAGE
                )
            )
            behandlingRepository.leggTilNyttAktivtSteg(
                påklagetKlage.id,
                StegTilstand(
                    stegType = StegType.FATTE_VEDTAK,
                    stegStatus = StegStatus.AVSLUTTER,
                    tidspunkt = påklagetVedtaksdato.atTime(12, 0)
                )
            )
            repositoryProvider.provide<PåklagetBehandlingRepository>().lagre(
                behandling.id,
                PåklagetBehandlingVurdering(
                    påklagetVedtakType = PåklagetVedtakType.KELVIN_BEHANDLING,
                    påklagetBehandling = påklagetKlage.id,
                    påklagetTilbakekrevingsbehandling = null,
                    vurdertAv = Bruker("Saksbehandler"),
                    opprettet = Instant.now()
                )
            )

            assertThat(
                brevUtlederService.utledBehovForMeldingOmVedtak(behandling.id, rettighetsperiode)
            ).isEqualTo(
                KlageOpprettholdelse(
                    påklagetVedtaksdato = påklagetVedtaksdato,
                    klagedato = klagedato,
                    begrunnelseNavKontor = "Avvisningen opprettholdes",
                    begrunnelseNay = null
                )
            )
        }

        @Test
        fun `opprettholdt klage med bare vurdering fra Nav-kontor tar med begrunnelsen`() {
            val behandling = gittKlageMedVurderinger(
                begrunnelseNavKontor = "Begrunnelse fra Nav-kontor",
                begrunnelseNay = null
            )

            val resultat = brevUtlederService.utledBehovForMeldingOmVedtak(behandling.id, rettighetsperiode)

            assertThat(resultat).isEqualTo(
                KlageOpprettholdelse(
                    begrunnelseNavKontor = "Begrunnelse fra Nav-kontor",
                    begrunnelseNay = null,
                    påklagetVedtaksdato = påklagetVedtaksdato,
                    klagedato = klagedato
                )
            )
        }

        @Test
        fun `opprettholdt klage med bare vurdering fra NAY tar med begrunnelsen`() {
            val behandling = gittKlageMedVurderinger(
                begrunnelseNavKontor = null,
                begrunnelseNay = "Begrunnelse fra NAY"
            )

            val resultat = brevUtlederService.utledBehovForMeldingOmVedtak(behandling.id, rettighetsperiode)

            assertThat(resultat).isEqualTo(
                KlageOpprettholdelse(
                    begrunnelseNavKontor = null,
                    begrunnelseNay = "Begrunnelse fra NAY",
                    påklagetVedtaksdato = påklagetVedtaksdato,
                    klagedato = klagedato
                )
            )
        }

        @Test
        fun `opprettholdt klage tar med begrunnelsene fra begge enheter`() {
            val behandling = gittKlageMedVurderinger(
                begrunnelseNavKontor = "Begrunnelse fra Nav-kontor",
                begrunnelseNay = "Begrunnelse fra NAY",
            )

            val resultat = brevUtlederService.utledBehovForMeldingOmVedtak(behandling.id, rettighetsperiode)

            assertThat(resultat).isEqualTo(
                KlageOpprettholdelse(
                    begrunnelseNavKontor = "Begrunnelse fra Nav-kontor",
                    begrunnelseNay = "Begrunnelse fra NAY",
                    påklagetVedtaksdato = påklagetVedtaksdato,
                    klagedato = klagedato
                )
            )
        }

        @Test
        fun `delvis omgjort klage tar med begrunnelsene fra begge enheter`() {
            val behandling = gittKlageMedVurderinger(
                begrunnelseNavKontor = "Nav-kontoret opprettholder",
                begrunnelseNay = "NAY omgjør",
                innstillingNay = KlageInnstilling.OMGJØR
            )

            val resultat = brevUtlederService.utledBehovForMeldingOmVedtak(behandling.id, rettighetsperiode)

            assertThat(resultat).isEqualTo(
                KlageOpprettholdelse(
                    begrunnelseNavKontor = "Nav-kontoret opprettholder",
                    begrunnelseNay = "NAY omgjør",
                    påklagetVedtaksdato = påklagetVedtaksdato,
                    klagedato = klagedato
                )
            )
        }

        private fun gittKlageMedVurderinger(
            begrunnelseNavKontor: String?,
            begrunnelseNay: String?,
            innstillingNay: KlageInnstilling = KlageInnstilling.OPPRETTHOLD
        ): Behandling {
            val sakId = SakId(Random.nextLong())
            val behandling = gittBehandling(typeBehandling = TypeBehandling.Klage, sakId = sakId)
            val vurdertAv = Bruker("Saksbehandler")
            val opprettet = Instant.now()
            val påklagetBehandling = gittBehandling(
                sakId = behandling.sakId,
                status = Status.AVSLUTTET,
                vedtakstidspunkt = påklagetVedtaksdato.atTime(12, 0)
            )

            repositoryProvider.provide<PåklagetBehandlingRepository>().lagre(
                behandling.id,
                PåklagetBehandlingVurdering(
                    påklagetVedtakType = PåklagetVedtakType.KELVIN_BEHANDLING,
                    påklagetBehandling = påklagetBehandling.id,
                    påklagetTilbakekrevingsbehandling = null,
                    vurdertAv = vurdertAv,
                    opprettet = opprettet
                )
            )
            repositoryProvider.provide<MottattDokumentRepository>().lagre(
                MottattDokument(
                    referanse = InnsendingReferanse(JournalpostId(Random.nextLong().toString())),
                    sakId = behandling.sakId,
                    behandlingId = behandling.id,
                    mottattTidspunkt = klagedato.plusDays(1).atStartOfDay(),
                    type = InnsendingType.KLAGE,
                    kanal = Kanal.DIGITAL,
                    strukturertDokument = StrukturertDokument(KlageV0(kravMottatt = klagedato))
                )
            )

            repositoryProvider.provide<PåklagetBehandlingRepository>().lagre(
                behandling.id,
                PåklagetBehandlingVurdering(
                    påklagetVedtakType = PåklagetVedtakType.KELVIN_BEHANDLING,
                    påklagetBehandling = påklagetBehandling.id,
                    påklagetTilbakekrevingsbehandling = null,
                    vurdertAv = vurdertAv,
                    opprettet = opprettet
                )
            )
            repositoryProvider.provide<MottattDokumentRepository>().lagre(
                MottattDokument(
                    referanse = InnsendingReferanse(
                        InnsendingReferanse.Type.JOURNALPOST,
                        UUID.randomUUID().toString()
                    ),
                    sakId = behandling.sakId,
                    behandlingId = behandling.id,
                    mottattTidspunkt = klagedato.atStartOfDay(),
                    type = InnsendingType.KLAGE,
                    kanal = Kanal.DIGITAL,
                    strukturertDokument = StrukturertDokument(KlageV0(kravMottatt = klagedato))
                )
            )

            repositoryProvider.provide<FormkravRepository>().lagre(
                behandling.id,
                FormkravVurdering(
                    begrunnelse = "Formkravene er oppfylt",
                    erBrukerPart = true,
                    erFristOverholdt = true,
                    likevelBehandles = null,
                    erKonkret = true,
                    erSignert = true,
                    vurdertAv = vurdertAv,
                    opprettet = opprettet
                )
            )
            repositoryProvider.provide<BehandlendeEnhetRepository>().lagre(
                behandling.id,
                BehandlendeEnhetVurdering(
                    skalBehandlesAvNay = begrunnelseNay != null,
                    skalBehandlesAvKontor = begrunnelseNavKontor != null,
                    vurdertAv = vurdertAv,
                    opprettet = opprettet
                )
            )

            begrunnelseNavKontor?.let {
                repositoryProvider.provide<KlagebehandlingKontorRepository>().lagre(
                    behandling.id,
                    KlagevurderingKontor(
                        begrunnelse = it,
                        notat = "Internt notat fra Nav-kontor",
                        innstilling = KlageInnstilling.OPPRETTHOLD,
                        vilkårSomOpprettholdes = listOf(Hjemmel.FOLKETRYGDLOVEN_11_5),
                        vilkårSomOmgjøres = emptyList(),
                        vurdertAv = vurdertAv,
                        opprettet = opprettet
                    )
                )
            }

            begrunnelseNay?.let {
                repositoryProvider.provide<KlagebehandlingNayRepository>().lagre(
                    behandling.id,
                    KlagevurderingNay(
                        begrunnelse = it,
                        notat = "Internt notat fra NAY",
                        innstilling = innstillingNay,
                        vilkårSomOpprettholdes =
                            if (innstillingNay == KlageInnstilling.OPPRETTHOLD) {
                                listOf(Hjemmel.FOLKETRYGDLOVEN_11_6)
                            } else {
                                emptyList()
                            },
                        vilkårSomOmgjøres =
                            if (innstillingNay == KlageInnstilling.OMGJØR) {
                                listOf(Hjemmel.FOLKETRYGDLOVEN_11_6)
                            } else {
                                emptyList()
                            },
                        vurdertAv = vurdertAv,
                        opprettet = opprettet
                    )
                )
            }

            return behandling
        }
    }

    private fun arbeidsopptrappingGrunnlag(
        revurdering: Behandling,
        fraDato: LocalDate,
        tilDato: LocalDate
    ) = listOf(
        ArbeidsopptrappingVurdering(
            begrunnelse = "...",
            fom = fraDato,
            reellMulighetTilOpptrapping = true,
            rettPaaAAPIOpptrapping = true,
            vurdertAv = Bruker("Bruker"),
            opprettet = Instant.now(),
            vurdertIBehandling = revurdering.id,
            tom = tilDato
        )
    )

    private fun grunnlagInntekt(år: Int, inntekt: Int): GrunnlagInntekt {
        return GrunnlagInntekt(
            år = Year.of(år),
            inntektIKroner = Beløp(inntekt),
            grunnbeløp = Beløp(0),
            inntektIG = GUnit(0),
            inntekt6GBegrenset = GUnit(0),
            er6GBegrenset = false
        )
    }

    private fun aktivitetspliktBruddOppfylt(
        id: BehandlingId,
        fra: LocalDate = LocalDate.now()
    ): Aktivitetsplikt11_7Vurdering {
        return aktivitetspliktBrudd(id, fra).copy(erOppfylt = true, utfall = null)
    }

    private fun aktivitetspliktBrudd(id: BehandlingId, fra: LocalDate = LocalDate.now()): Aktivitetsplikt11_7Vurdering {
        return Aktivitetsplikt11_7Vurdering(
            begrunnelse = "",
            erOppfylt = false,
            utfall = no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt.Utfall.STANS,
            vurdertAv = Bruker(""),
            fom = fra,
            opprettet = Instant.now(),
            vurdertIBehandling = id,
            skalIgnorereVarselFrist = false
        )
    }

    private fun gittBehandling(
        typeBehandling: TypeBehandling? = null,
        forrigeBehandlingId: BehandlingId? = null,
        sakId: SakId = SakId(Random.nextLong()),
        status: Status = Status.OPPRETTET,
        årsakTilOpprettelse: ÅrsakTilOpprettelse = ÅrsakTilOpprettelse.SØKNAD,
        vurderingsbehov: List<Vurderingsbehov> = listOf(Vurderingsbehov.MOTTATT_SØKNAD),
        virkningstidspunkt: LocalDate = this.virkningstidspunkt,
        vedtakstidspunkt: LocalDateTime = virkningstidspunkt.atStartOfDay(),
    ): Behandling {
        val typeBehandling = typeBehandling
            ?: if (forrigeBehandlingId == null) TypeBehandling.Førstegangsbehandling else TypeBehandling.Revurdering
        val forrigeBehandlingId = forrigeBehandlingId
            ?: if (typeBehandling == TypeBehandling.Revurdering) gittBehandling().id else null

        val behandling = behandlingRepository.opprettBehandling(
            sakId = sakId,
            typeBehandling = typeBehandling,
            forrigeBehandlingId = forrigeBehandlingId,
            vurderingsbehovOgÅrsak = VurderingsbehovOgÅrsak(
                vurderingsbehov = vurderingsbehov.map { VurderingsbehovMedPeriode(it) },
                årsak = årsakTilOpprettelse,
            )
        )
        behandlingRepository.oppdaterBehandlingStatus(behandling.id, status)
        vedtakRepository.lagre(
            behandlingId = behandling.id,
            vedtakstidspunkt = vedtakstidspunkt,
            virkningstidspunkt = virkningstidspunkt,
        )

        return behandling
    }

    private fun gittUnderveisGrunnlag(
        behandlingId: BehandlingId,
        vararg underveisperioder: Underveisperiode
    ): UnderveisGrunnlag {
        underveisRepository.lagre(
            behandlingId,
            underveisperioder.toList(),
            object : Faktagrunnlag {},
        )

        return underveisRepository.hent(behandlingId)
    }

    private fun gittTjenestepensjon(
        behandlingId: BehandlingId,
        fom: LocalDate = virkningstidspunkt,
        tom: LocalDate? = null,
    ) {
        tjenestePensjonRepository.lagre(
            behandlingId,
            listOf(
                TjenestePensjonForhold(
                    ordning = TjenestePensjonOrdning("Testpensjon", "1234", "123456789"),
                    ytelser = setOf(
                        TjenestePensjonYtelse(
                            innmeldtYtelseFom = fom,
                            ytelseType = YtelseTypeCode.UFORE,
                            ytelseIverksattFom = fom,
                            ytelseIverksattTom = tom,
                            ytelseId = 1,
                        ),
                    ),
                ),
            ),
        )
    }

    private fun gittTjenestepensjonRefusjonskravVurdering(
        sakId: SakId,
        behandlingId: BehandlingId,
        harKrav: Boolean = false,
        fom: LocalDate? = null,
        tom: LocalDate? = null,
        begrunnelse: String = "Grunn",
    ): TjenestepensjonRefusjonskravVurdering {
        tpRefusjonskravRepository.lagre(
            sakId,
            behandlingId,
            TjenestepensjonRefusjonskravVurdering(
                harKrav = harKrav,
                fom = fom,
                tom = tom,
                begrunnelse = begrunnelse,
            ),
        )
        return tpRefusjonskravRepository.hent(behandlingId)
    }

    private fun underveisperiode(
        periode: Periode,
        rettighetsType: RettighetsType?,
        utfall: Utfall,
        fastsattArbeidsevne: Prosent = Prosent.`100_PROSENT`
    ): Underveisperiode {
        return Underveisperiode(
            periode = periode,
            meldePeriode = periode,
            utfall = utfall,
            rettighetsType = rettighetsType,
            avslagsårsak = when (utfall) {
                Utfall.OPPFYLT, Utfall.IKKE_VURDERT, Utfall.IKKE_RELEVANT -> null
                Utfall.IKKE_OPPFYLT -> UnderveisÅrsak.IKKE_GRUNNLEGGENDE_RETT
            },
            grenseverdi = Prosent.`100_PROSENT`,
            institusjonsoppholdReduksjon = Prosent.`0_PROSENT`,
            arbeidsgradering = ArbeidsGradering(
                totaltAntallTimer = TimerArbeid(BigDecimal(0)),
                andelArbeid = Prosent.`0_PROSENT`,
                fastsattArbeidsevne = fastsattArbeidsevne,
                gradering = Prosent.`100_PROSENT`,
                opplysningerMottatt = null,
            ),
            trekk = Dagsatser(0),
            brukerAvKvoter = emptySet(),
            meldepliktStatus = null,
            meldepliktGradering = Prosent.`0_PROSENT`,
        )
    }

    private fun gittDynamiskUnderveisGrunnlag(
        behandlingId: BehandlingId,
        førsteDagMedYtelse: LocalDate = 1 januar 2025,
        sisteDagMedYtelse: LocalDate = 31 august 2025,
        rettighetsType: RettighetsType = RettighetsType.BISTANDSBEHOV,
    ): UnderveisGrunnlag {
        val antallDager = ChronoUnit.DAYS.between(førsteDagMedYtelse, sisteDagMedYtelse)
        val midtMellomDag = førsteDagMedYtelse.plusDays(antallDager / 2)
        return gittUnderveisGrunnlag(
            behandlingId,
            underveisperiode(
                periode = Periode(førsteDagMedYtelse, midtMellomDag),
                rettighetsType = rettighetsType,
                utfall = Utfall.OPPFYLT,
            ),
            underveisperiode(
                periode = Periode(midtMellomDag, sisteDagMedYtelse),
                rettighetsType = rettighetsType,
                utfall = Utfall.OPPFYLT,
            ),
            underveisperiode(
                periode = Periode(sisteDagMedYtelse.plusDays(1), sisteDagMedYtelse.plusMonths(4)),
                rettighetsType = rettighetsType,
                utfall = Utfall.IKKE_VURDERT,
            )
        )
    }

    private fun sykdomsvurderingForBrevGrunnlag(): SykdomsvurderingForBrev {
        return SykdomsvurderingForBrev(
            behandlingId = BehandlingId(Random.nextLong()),
            vurdering = "Vurdering av sykdom",
            vurdertAv = Bruker("Veileder"),
            vurdertTidspunkt = LocalDateTime.now(),
        )
    }

    private fun gittUnderveisgrunnlagAvslag(behandlingId: BehandlingId) {
        gittUnderveisGrunnlag(
            behandlingId,
            underveisperiode(
                periode = Periode(1 januar 2025, 31 desember 2025),
                rettighetsType = RettighetsType.BISTANDSBEHOV,
                utfall = Utfall.IKKE_OPPFYLT,
            ),
        )
    }

    private fun stubTilkjentYtelse(
        dagsats: Beløp = Beløp("1000.00")
    ): Tidslinje<Tilkjent> {
        val førstePeriode = Periode(1 januar 2025, 30 juni 2025)
        val andrePeriode = Periode(1 juli 2025, 30 desember 2025)
        return tidslinjeOf(
            førstePeriode to tilkjentYtelse(dagsats, førstePeriode.tom),
            andrePeriode to tilkjentYtelse(dagsats, andrePeriode.tom),
        )
    }

    private fun tilkjentYtelse(dagsats: Beløp, utbetalingsdato: LocalDate): Tilkjent {
        return Tilkjent(
            dagsats = dagsats,
            gradering = Prosent.`100_PROSENT`,
            graderingGrunnlag = GraderingGrunnlag(
                samordningGradering = Prosent.`0_PROSENT`,
                institusjonGradering = Prosent.`0_PROSENT`,
                arbeidGradering = Prosent.`0_PROSENT`,
                samordningUføregradering = Prosent.`0_PROSENT`,
                samordningArbeidsgiverGradering = Prosent.`0_PROSENT`,
                meldepliktGradering = Prosent.`0_PROSENT`
            ),
            grunnlagsfaktor = GUnit(1),
            grunnbeløp = Beløp(300000),
            barnepensjonDagsats = Beløp(0),
            antallBarn = 0,
            barnetilleggsats = Beløp(0),
            barnetillegg = Beløp(0),
            utbetalingsdato = utbetalingsdato,
            minsteSats = Minstesats.IKKE_MINSTESATS,
            redusertDagsats = dagsats
        )
    }

    private fun vilkårAvslag(
        type: Vilkårtype,
        avslagsårsak: Avslagsårsak? = null,
        periode: Periode = Periode(1 januar 2025, 31 desember 2025)
    ) = Vilkår(
        type = type,
        vilkårsperioder = setOf(
            Vilkårsperiode(
                periode = periode,
                utfall = Utfall.IKKE_OPPFYLT,
                begrunnelse = "Generisk begrunnelse",
                avslagsårsak = avslagsårsak,
            ),
        ),
    )

    companion object {
        @JvmStatic
        fun revurderingAvslagsbrev(): Stream<Arguments> = Stream.of(
            Arguments.of(
                Vurderingsbehov.SYKDOM_ARBEVNE_BEHOV_FOR_BISTAND, false, Vilkårtype.SYKDOMSVILKÅRET,
                Avslagsårsak.IKKE_SYKDOM_SKADE_LYTE, TypeBrev.VEDTAK_AVSLAG_11_5,
            ),
            Arguments.of(
                Vurderingsbehov.MOTTATT_SØKNAD, false, Vilkårtype.SYKDOMSVILKÅRET,
                Avslagsårsak.IKKE_SYKDOM_SKADE_LYTE, TypeBrev.VEDTAK_AVSLAG_11_5,
            ),
            Arguments.of(
                Vurderingsbehov.SYKDOM_ARBEVNE_BEHOV_FOR_BISTAND, true, Vilkårtype.SYKDOMSVILKÅRET,
                Avslagsårsak.IKKE_SYKDOM_SKADE_LYTE, TypeBrev.VEDTAK_ENDRING,
            ),
            Arguments.of(
                Vurderingsbehov.SYKDOM_ARBEVNE_BEHOV_FOR_BISTAND, false, Vilkårtype.MEDLEMSKAP,
                Avslagsårsak.IKKE_MEDLEM, TypeBrev.VEDTAK_ENDRING,
            ),
        )

        @JvmStatic
        fun tjenestepensjonPerioder(): Stream<Arguments> = Stream.of(
            Arguments.of(null, null, false),
            Arguments.of(1 desember 2024, 31 desember 2024, false),
            Arguments.of(1 desember 2024, 1 januar 2025, true),
            Arguments.of(5 januar 2025, 8 januar 2025, true),
            Arguments.of(11 januar 2025, 20 januar 2025, false),
            Arguments.of(15 januar 2025, 21 januar 2025, true),
            Arguments.of(31 januar 2025, null, true),
            Arguments.of(1 februar 2025, null, false),
            Arguments.of(1 desember 2024, null, true),
        )

        @JvmStatic
        fun avslagsårsakTilBrevBehov(): Stream<Arguments> = Stream.of(
            Arguments.of(Avslagsårsak.BRUKER_OVER_67, TypeBrev.VEDTAK_FORLENGELSE_UNDER_ETT_ÅR_11_4),
            Arguments.of(Avslagsårsak.IKKE_MEDLEM, TypeBrev.VEDTAK_FORLENGELSE_UNDER_ETT_ÅR_MEDLEMSKAP),
            Arguments.of(Avslagsårsak.ORDINÆRKVOTE_BRUKT_OPP, TypeBrev.VEDTAK_FORLENGELSE_UNDER_ETT_ÅR_11_12),
            Arguments.of(Avslagsårsak.BRUDD_PÅ_OPPHOLDSKRAV_STANS, TypeBrev.VEDTAK_FORLENGELSE_UNDER_ETT_ÅR_11_3),
            Arguments.of(
                Avslagsårsak.IKKE_RETT_UNDER_STRAFFEGJENNOMFØRING,
                TypeBrev.VEDTAK_FORLENGELSE_UNDER_ETT_ÅR_11_26
            ),
            Arguments.of(Avslagsårsak.ANNEN_FULL_YTELSE, TypeBrev.VEDTAK_FORLENGELSE_UNDER_ETT_ÅR_11_27),
        )

        @JvmStatic
        fun automatiskStans1118Brevtyper(): Stream<Arguments> = Stream.of(
            Arguments.of(UføreSøknadVedtakResultat.JA_INNVILGET_GRADERT, TypeBrev.VEDTAK_11_18_OPPHØR_DELVIS_UFØR),
            Arguments.of(UføreSøknadVedtakResultat.JA_INNVILGET_FULL, TypeBrev.VEDTAK_11_18_OPPHØR_FULL_UFØR),
        )
    }
}


object BrevUtlederServiceTestUnleash : FakeUnleashBaseWithDefaultDisabled(
    enabledFlags = listOf(BehandlingsflytFeature.OvergangUfoereBrevbygger)
)

object TestPersoninfoBulkGateway : PersoninfoBulkGateway {
    override fun hentPersoninfoForIdenter(identer: List<Ident>): List<Personinfo> =
        identer.map { ident ->
            Personinfo(
                ident = ident,
                fornavn = "Test",
                mellomnavn = null,
                etternavn = "Person"
            )
        }
}