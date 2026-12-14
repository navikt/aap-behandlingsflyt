package no.nav.aap.behandlingsflyt.flyt

import no.nav.aap.behandlingsflyt.behandling.Resultat
import no.nav.aap.behandlingsflyt.behandling.ResultatUtleder
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løsning.AvklarSykdomLøsning
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løsning.ForeslåVedtakLøsning
import no.nav.aap.behandlingsflyt.behandling.brev.bestilling.TypeBrev
import no.nav.aap.behandlingsflyt.behandling.underveis.regler.Hverdager
import no.nav.aap.behandlingsflyt.behandling.underveis.regler.Hverdager.Companion.antallHverdager
import no.nav.aap.behandlingsflyt.behandling.underveis.regler.Hverdager.Companion.plusHverdager
import no.nav.aap.behandlingsflyt.behandling.underveis.regler.Hverdager.Companion.plussEtÅrMedHverdager
import no.nav.aap.behandlingsflyt.behandling.underveis.regler.ÅrMedHverdager
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.rettighetstype.RettighetstypeRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.underveis.UnderveisRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.underveis.Underveisperiode
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.RettighetsType
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Utfall
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Vilkårsperiode
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Vilkårtype
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.ArbeidsevneNedsattValg
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.flate.SykdomsvurderingLøsningDto
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.kontrakt.behandling.Status
import no.nav.aap.behandlingsflyt.kontrakt.statistikk.Vurderingsbehov
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.saksbehandler.sykdom.SykdomRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.postgresRepositoryRegistry
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingRepository
import no.nav.aap.behandlingsflyt.test.april
import no.nav.aap.behandlingsflyt.test.minimalGatewayProvider
import no.nav.aap.behandlingsflyt.unleash.BehandlingsflytFeature
import no.nav.aap.behandlingsflyt.unleash.UnleashGateway
import no.nav.aap.komponenter.dbconnect.transaction
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.verdityper.dokument.JournalpostId
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Assumptions.assumeFalse
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedClass
import org.junit.jupiter.params.provider.MethodSource
import java.time.LocalDate
import kotlin.reflect.KClass

@ParameterizedClass
@MethodSource("unleashTestDataSource")
class SykepengeerstatningFlytTest(val unleashGateway: KClass<UnleashGateway>) :
    AbstraktFlytOrkestratorTest(unleashGateway) {
    @Test
    fun `Sykepengeerstatning med yrkesskade`() {
        val søknadsdato = 1 april 2025
        val person = TestPersoner.PERSON_MED_YRKESSKADE()
        var (sak, behandling) = sendInnFørsteSøknad(
            person = person,
            mottattTidspunkt = søknadsdato.atStartOfDay(),
        )

        behandling = behandling.medKontekst {
            assertThat(avklaringsbehovSomMåLøses).isNotEmpty()
            assertThat(behandling.status()).isEqualTo(Status.UTREDES)
        }
            .løsSykdom(
                sak.rettighetsperiode.fom,
                vissVarighet = false,
                erNedsettelseIArbeidsevneMerEnnYrkesskadeGrense = true
            )
            .medKontekst {
                assertThat(avklaringsbehovSomMåLøses.map { it.definisjon }).describedAs(
                    "Bistandsbehov skal ikke vurderes hvis viss varighet er nei"
                ).doesNotContain(Definisjon.AVKLAR_BISTANDSBEHOV)
                validerAtSykdomsvurderingHarSattNedsattArbeidsevneMedForbigåendeValg(behandling.id)
            }
            .løsRefusjonskrav()
            .løsSykdomsvurderingBrev()
            .bekreftVurderinger()
            .kvalitetssikre()
            .medKontekst {
                assertThat(avklaringsbehovSomMåLøses.map { it.definisjon }).describedAs(
                    "Person med yrkesskade skal gi avklaringsbehov for yrkesskade"
                ).containsExactly(Definisjon.AVKLAR_YRKESSKADE)
            }
            .løsYrkesskade(person)
            .medKontekst {
                assertThat(avklaringsbehovSomMåLøses.map { it.definisjon }).describedAs(
                    "Viss varighet false skal gi avklaringsbehov for sykepengeerstatning"
                ).containsExactly(Definisjon.AVKLAR_SYKEPENGEERSTATNING)
            }
            .løsSykepengeerstatning(søknadsdato to true)
            .medKontekst {
                assertThat(avklaringsbehovSomMåLøses.map { it.definisjon }).describedAs(
                    "Forutgående medlemskap skal ikke vurderes for yrkesskade"
                ).doesNotContain(Definisjon.AVKLAR_FORUTGÅENDE_MEDLEMSKAP)
            }
            .løsBeregningstidspunkt(søknadsdato)
            .løsYrkesskadeInntekt(person.yrkesskade)
            .løsOppholdskrav(søknadsdato)
            .løsAndreStatligeYtelser()
            .løsAvklaringsBehov(ForeslåVedtakLøsning())
            .fattVedtak()
            .assertRettighetstype(
                Periode(
                    sak.rettighetsperiode.fom,
                    sak.rettighetsperiode.fom.plusHverdager(Hverdager(131)).minusDays(1),
                ) to RettighetsType.SYKEPENGEERSTATNING,
            )
            .medKontekst {
                assertThat(this.behandling.status()).isEqualTo(Status.IVERKSETTES)

                val resultat = ResultatUtleder(repositoryProvider, minimalGatewayProvider()).utledResultatFørstegangsBehandling(behandling.id)
                assertThat(resultat).isEqualTo(Resultat.INNVILGELSE)
            }

    }

    private fun validerAtSykdomsvurderingHarSattNedsattArbeidsevneMedForbigåendeValg(id: BehandlingId) {
        dataSource.transaction { connection ->
            val sykdomsgrunnlag = SykdomRepositoryImpl(connection).hent(id)
            val vurderinger = sykdomsgrunnlag.sykdomsvurderinger
            assertThat(vurderinger).hasSize(1)
            assertThat(vurderinger.first().harNedsattArbeidsevne).isEqualTo(ArbeidsevneNedsattValg.JA_FORBIGÅENDE_PROBLEMER)
        }
    }

    @Test
    fun `revurdere sykepengeerstatning - skal ikke trigge 11-13 om gjelderFra ikke er kravdato`() {
        val sak = happyCaseFørstegangsbehandling(sendMeldekort = false)
        val gjelderFra = sak.rettighetsperiode.fom.plusMonths(1)

        revurdereFramTilOgMedSykdom(sak, gjelderFra)
            .løsBistand(gjelderFra)
            .løsSykdomsvurderingBrev()
            .bekreftVurderinger()
            .medKontekst {
                assertThat(this.avklaringsbehovSomMåLøses).extracting<Definisjon> { it.definisjon }
                    .describedAs("Siden vurderingenGjelderFra ikke er lik kravdato (rettighetsperiode.fom), så skal man ikke vurdere 11-13")
                    .containsExactlyInAnyOrder(Definisjon.FATTE_VEDTAK)  // ingen avklaringsbehov løst av NAY, gå rett til fatte vedtak
            }
            .fattVedtak()
            .medKontekst {
                val underveisGrunnlag = repositoryProvider.provide<UnderveisRepository>().hent(this.behandling.id)

                assertThat(underveisGrunnlag.perioder).isNotEmpty
                assertThat(underveisGrunnlag.perioder).extracting<RettighetsType>(Underveisperiode::rettighetsType)
                    .allSatisfy { rettighetsType ->
                        assertThat(rettighetsType).isEqualTo(RettighetsType.BISTANDSBEHOV)
                    }
            }
    }

    @Test
    fun `revurdere 11-13 på ordinær AAP skal kreve ny vurdering av 11-5`() {
        val sak = happyCaseFørstegangsbehandling(sendMeldekort = false)
        val forrigeBehandling = dataSource.transaction(readOnly = true) { connection ->
            val behandlingRepository = postgresRepositoryRegistry.provider(connection).provide<BehandlingRepository>()
            val forrigeBehandlingId =
                behandlingRepository.finnGjeldendeVedtattBehandlingForSak(sak.id)!!.behandlingId
            behandlingRepository.hent(forrigeBehandlingId)
        }

        val forrigeRettighetstyper = dataSource.transaction(readOnly = true) { connection ->
            postgresRepositoryRegistry.provider(connection)
                .provide<RettighetstypeRepository>()
                .hent(forrigeBehandling.id)
                .rettighetstypeTidslinje
                .segmenter()
                .map { it.verdi }
        }
        assertThat(forrigeRettighetstyper).contains(RettighetsType.BISTANDSBEHOV)

        sak.opprettManuellRevurdering(Vurderingsbehov.REVURDER_SYKEPENGEERSTATNING)
            .medKontekst {
                assertThat(avklaringsbehovSomMåLøses.map { it.definisjon })
                    .containsExactly(Definisjon.AVKLAR_SYKDOM)
            }
            .løsSykdom(sak.rettighetsperiode.fom)
            .medKontekst {
                assertThat(avklaringsbehovSomMåLøses.map { it.definisjon })
                    .doesNotContain(Definisjon.AVKLAR_BISTANDSBEHOV, Definisjon.AVKLAR_SYKEPENGEERSTATNING)
            }
    }

    @Test
    fun `ikke sykdom viss varighet, men skal få innvilget 11-13 sykepengererstatning`() {
        val søknadsdato = LocalDate.now()

        // Sender inn en søknad
        var (sak, behandling) = sendInnFørsteSøknad(mottattTidspunkt = søknadsdato.atStartOfDay())

        assertThat(behandling.status()).isEqualTo(Status.UTREDES)

        behandling = behandling.løsAvklaringsBehov(
            AvklarSykdomLøsning(
                løsningerForPerioder = listOf(
                    SykdomsvurderingLøsningDto(
                        begrunnelse = "Er syk nok",
                        dokumenterBruktIVurdering = listOf(JournalpostId("123123")),
                        harSkadeSykdomEllerLyte = true,
                        erSkadeSykdomEllerLyteVesentligdel = true,
                        erNedsettelseIArbeidsevneMerEnnHalvparten = true,
                        // Nei på denne gir mulighet til å innvilge på 11-13
                        erNedsettelseIArbeidsevneMerEnnYrkesskadeGrense = null,
                        harNedsattArbeidsevne = ArbeidsevneNedsattValg.JA_FORBIGÅENDE_PROBLEMER,
                        yrkesskadeBegrunnelse = null,
                        fom = sak.rettighetsperiode.fom,
                        tom = null,
                    )
                )
            ),
        )
            .løsRefusjonskrav()
            .løsSykdomsvurderingBrev()
            .bekreftVurderinger()
            .kvalitetssikre()
            .medKontekst {
                assertThat(avklaringsbehovSomMåLøses).extracting<Definisjon> { it.definisjon }
                    .contains(Definisjon.AVKLAR_SYKEPENGEERSTATNING)
            }
            .løsSykepengeerstatning(søknadsdato to true)
            .løsBeregningstidspunkt()
            .løsOppholdskrav(søknadsdato)
            .løsAndreStatligeYtelser()
            .medKontekst {
                assertThat(avklaringsbehovSomMåLøses).anySatisfy { avklaringsbehov ->
                    assertThat(avklaringsbehov.definisjon).isEqualTo(
                        Definisjon.FORESLÅ_VEDTAK
                    )
                }
                assertThat(behandling.status()).isEqualTo(Status.UTREDES)
            }
            .løsAvklaringsBehov(ForeslåVedtakLøsning()).medKontekst {
                // Saken står til To-trinnskontroll hos beslutter
                assertThat(avklaringsbehovSomMåLøses).anySatisfy { assertThat(it.definisjon == Definisjon.FATTE_VEDTAK).isTrue() }
                assertThat(behandling.status()).isEqualTo(Status.UTREDES)
            }
            .fattVedtak()
            .medKontekst {
                assertThat(this.behandling.status()).isEqualTo(Status.IVERKSETTES)

                val resultat = ResultatUtleder(repositoryProvider, minimalGatewayProvider()).utledResultatFørstegangsBehandling(behandling.id)
                assertThat(resultat).isEqualTo(Resultat.INNVILGELSE)
            }
            .løsVedtaksbrev()
            .medKontekst {
                assertThat(this.behandling.status()).isEqualTo(Status.AVSLUTTET)

                val vilkårsresultat = hentVilkårsresultat(behandlingId = behandling.id)
                val sykepengeerstatningvilkåret = vilkårsresultat.finnVilkår(Vilkårtype.SYKEPENGEERSTATNING)

                assertThat(sykepengeerstatningvilkåret.vilkårsperioder()).hasSize(1).first()
                    .extracting(Vilkårsperiode::erOppfylt, Vilkårsperiode::innvilgelsesårsak)
                    .containsExactly(true, null)

                val resultat = ResultatUtleder(repositoryProvider, minimalGatewayProvider()).utledResultatFørstegangsBehandling(behandling.id)

                assertThat(resultat).isEqualTo(Resultat.INNVILGELSE)
            }
            .assertRettighetstype(
                Periode(
                    sak.rettighetsperiode.fom,
                    sak.rettighetsperiode.fom.plusHverdager(Hverdager(131)).minusDays(1)
                ) to RettighetsType.SYKEPENGEERSTATNING
            )

        // Verifisere at det går an å kun 1 mnd med sykepengeerstatning
        val revurderingFom = søknadsdato.plusMonths(1)
        val revurdering = sak.opprettManuellRevurdering(
            listOf(Vurderingsbehov.SYKDOM_ARBEVNE_BEHOV_FOR_BISTAND),
        )
            .løsSykdom(vurderingGjelderFra = revurderingFom)
            .løsBistand(revurderingFom)
            .medKontekst {
                assertThat(this.avklaringsbehovSomMåLøses.map { it.definisjon }).containsOnly(Definisjon.SKRIV_SYKDOMSVURDERING_BREV)
            }
            .løsSykdomsvurderingBrev()
            .bekreftVurderinger()
            .medKontekst {
                assertThat(this.avklaringsbehovSomMåLøses.map { it.definisjon }).containsOnly(Definisjon.AVKLAR_VEDTAKSLENGDE)
            }
            .løsVedtakslengde(revurderingFom, søknadsdato.plussEtÅrMedHverdager(ÅrMedHverdager.FØRSTE_ÅR))
            .medKontekst {
                assertThat(this.avklaringsbehovSomMåLøses.map { it.definisjon }).containsOnly(Definisjon.FORESLÅ_VEDTAK)
            }
            .løsAvklaringsBehov(ForeslåVedtakLøsning())
            .medKontekst {
                assertThat(this.avklaringsbehovSomMåLøses.map { it.definisjon }).containsOnly(Definisjon.FATTE_VEDTAK)
            }
            .fattVedtak()
            .løsVedtaksbrev(TypeBrev.VEDTAK_ENDRING)
            .assertRettighetstype(
                Periode(
                    søknadsdato,
                    søknadsdato.plusMonths(1).minusDays(1)
                ) to RettighetsType.SYKEPENGEERSTATNING,
                Periode(
                    revurderingFom,
                    søknadsdato.plussEtÅrMedHverdager(ÅrMedHverdager.FØRSTE_ÅR)
                ) to RettighetsType.BISTANDSBEHOV
            )

        // Revurdering nr 2, innvilger sp-erstatning på nytt
        val førstePeriodeSykepengeerstatning = Periode(søknadsdato, søknadsdato.plusMonths(1).minusDays(1))

        val revurdering2Fom = søknadsdato.plusMonths(2)
        sak.opprettManuellRevurdering(
            listOf(Vurderingsbehov.SYKDOM_ARBEVNE_BEHOV_FOR_BISTAND),
        )
            .medKontekst {
                assertThat(this.behandling.id).isNotEqualTo(revurdering.id)
            }
            .løsAvklaringsBehov(
                AvklarSykdomLøsning(
                    løsningerForPerioder = listOf(
                        SykdomsvurderingLøsningDto(
                            begrunnelse = "Er syk nok",
                            dokumenterBruktIVurdering = listOf(JournalpostId("123123")),
                            harSkadeSykdomEllerLyte = true,
                            erSkadeSykdomEllerLyteVesentligdel = true,
                            erNedsettelseIArbeidsevneMerEnnHalvparten = true,
                            erNedsettelseIArbeidsevneMerEnnYrkesskadeGrense = null,
                            harNedsattArbeidsevne = ArbeidsevneNedsattValg.JA_FORBIGÅENDE_PROBLEMER,
                            yrkesskadeBegrunnelse = null,
                            fom = revurdering2Fom,
                            tom = null,
                        )
                    )
                )
            )
            .løsBistand(revurdering2Fom, true)
            .løsOvergangArbeid(Utfall.IKKE_OPPFYLT, søknadsdato)
            .løsSykdomsvurderingBrev()
            .bekreftVurderinger()
            .løsSykepengeerstatning(søknadsdato.plusMonths(2) to true)
            .assertRettighetstype(
                førstePeriodeSykepengeerstatning to
                        RettighetsType.SYKEPENGEERSTATNING,
                Periode(søknadsdato.plusMonths(1), søknadsdato.plusMonths(2).minusDays(1)) to
                        RettighetsType.BISTANDSBEHOV,
                Periode(
                    søknadsdato.plusMonths(2),
                    søknadsdato.plusMonths(2).plusHverdager(
                        Hverdager(131) - førstePeriodeSykepengeerstatning.antallHverdager()
                    ).minusDays(1)
                ) to
                        RettighetsType.SYKEPENGEERSTATNING,
            )
    }


    @Test
    fun `ikke sykdom viss varighet, endrer rettighetsperiode etter 11-5 - skal ikke få spørsmål om 11-6`() {
        // Med manuell kravvurdering settes rettighetsperioden av KravSteg, så VURDER_RETTIGHETSPERIODE finnes ikke.
        assumeFalse(
            unleashGateway.objectInstance!!.isEnabled(BehandlingsflytFeature.KravManuellVurdering),
            "Manuell overstyring av rettighetsperioden er erstattet av vurdering av kravet"
        )
        val søknadsdato = LocalDate.now()

        // Sender inn en søknad
        var (sak, behandling) = sendInnFørsteSøknad(mottattTidspunkt = søknadsdato.atStartOfDay())

        assertThat(behandling.status()).isEqualTo(Status.UTREDES)

        val nyStartDato = søknadsdato.minusDays(7)
        behandling.løsAvklaringsBehov(
            AvklarSykdomLøsning(
                løsningerForPerioder = listOf(
                    SykdomsvurderingLøsningDto(
                        begrunnelse = "Er syk nok 1",
                        dokumenterBruktIVurdering = listOf(JournalpostId("123123")),
                        harSkadeSykdomEllerLyte = true,
                        erSkadeSykdomEllerLyteVesentligdel = true,
                        erNedsettelseIArbeidsevneMerEnnHalvparten = true,
                        erNedsettelseIArbeidsevneMerEnnYrkesskadeGrense = null,
                        // Nei på denne gir mulighet til å innvilge på 11-13
                        harNedsattArbeidsevne = ArbeidsevneNedsattValg.JA_FORBIGÅENDE_PROBLEMER,
                        yrkesskadeBegrunnelse = null,
                        fom = sak.rettighetsperiode.fom,
                        tom = null,
                    )
                )
            ),
        )
        behandling = sak.opprettManuellRevurdering(
            vurderingsbehov = listOf(Vurderingsbehov.VURDER_RETTIGHETSPERIODE),
        )
        behandling.løsRettighetsperiode(nyStartDato)
            .løsAvklaringsBehov(
                AvklarSykdomLøsning(
                    løsningerForPerioder = listOf(
                        SykdomsvurderingLøsningDto(
                            begrunnelse = "Er syk nok 2",
                            dokumenterBruktIVurdering = listOf(JournalpostId("123123")),
                            harSkadeSykdomEllerLyte = true,
                            erSkadeSykdomEllerLyteVesentligdel = true,
                            erNedsettelseIArbeidsevneMerEnnHalvparten = true,
                            erNedsettelseIArbeidsevneMerEnnYrkesskadeGrense = null,
                            // Nei på denne gir mulighet til å innvilge på 11-13
                            harNedsattArbeidsevne = ArbeidsevneNedsattValg.JA_FORBIGÅENDE_PROBLEMER,
                            yrkesskadeBegrunnelse = null,
                            fom = nyStartDato,
                            tom = null,
                        )
                    )
                ),
            ).medKontekst {
                assertThat(avklaringsbehovSomMåLøses).extracting<Definisjon> { it.definisjon }
                    .doesNotContain(Definisjon.AVKLAR_BISTANDSBEHOV)
            }

    }

    @Test
    fun `happy case førstegangsbehandling + revurder førstegangssøknad, gi sykepengererstatning hele perioden`() {
        val sak = happyCaseFørstegangsbehandling(sendMeldekort = false)

        sak.opprettManuellRevurdering(Vurderingsbehov.REVURDER_SYKEPENGEERSTATNING)
            .løsSykdom(sak.rettighetsperiode.fom, vissVarighet = false)
            .løsSykdomsvurderingBrev()
            .bekreftVurderinger()
            .medKontekst {
                assertThat(this.avklaringsbehovSomMåLøses).extracting<Definisjon> { it.definisjon }
                    .describedAs("Siden vurderingenGjelderFra er lik kravdato (rettighetsperiode.fom), så kan man revurdere 11-13")
                    .containsExactlyInAnyOrder(Definisjon.AVKLAR_SYKEPENGEERSTATNING)
            }
            .løsSykepengeerstatning(sak.rettighetsperiode.fom to true)
            .medKontekst {
                assertThat(this.avklaringsbehovSomMåLøses).extracting<Definisjon> { it.definisjon }
                    .containsExactlyInAnyOrder(Definisjon.FORESLÅ_VEDTAK)
            }
            .løsAvklaringsBehov(ForeslåVedtakLøsning())
            .fattVedtak()
            .assertRettighetstype(
                Periode(
                    sak.rettighetsperiode.fom,
                    sak.rettighetsperiode.fom.plusHverdager(Hverdager(131)).minusDays(1)
                ) to
                        RettighetsType.SYKEPENGEERSTATNING
            )
            .løsVedtaksbrev(TypeBrev.VEDTAK_ENDRING)

        sak.opprettManuellRevurdering(Vurderingsbehov.REVURDER_SYKEPENGEERSTATNING)
            .medKontekst {
                assertThat(avklaringsbehovSomMåLøses.map { it.definisjon })
                    .containsExactly(Definisjon.AVKLAR_SYKEPENGEERSTATNING)
            }
    }


}