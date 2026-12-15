package no.nav.aap.behandlingsflyt.flyt

import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.AvklaringsbehovRepository
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.VurderingEndretService
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løsning.AvklarSamordningGraderingLøsning
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løsning.AvklarSykdomLøsning
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løsning.FastsettBeregningstidspunktLøsning
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løsning.ForeslåVedtakLøsning
import no.nav.aap.behandlingsflyt.behandling.samordning.Ytelse
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Vilkårtype
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.beregning.BeregningstidspunktVurderingDto
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.samordning.SamordningVurderingData
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.samordning.VurderingerForSamordning
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.ArbeidsevneNedsattValg
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.flate.SykdomsvurderingLøsningDto
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.kontrakt.behandling.Status
import no.nav.aap.behandlingsflyt.kontrakt.behandling.TypeBehandling
import no.nav.aap.behandlingsflyt.kontrakt.statistikk.Vurderingsbehov
import no.nav.aap.behandlingsflyt.kontrakt.steg.StegType
import no.nav.aap.behandlingsflyt.repository.postgresRepositoryRegistry
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.Behandling
import no.nav.aap.behandlingsflyt.unleash.UnleashGateway
import no.nav.aap.komponenter.dbconnect.transaction
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Bruker
import no.nav.aap.verdityper.dokument.JournalpostId
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedClass
import org.junit.jupiter.params.provider.MethodSource
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.reflect.KClass

@ParameterizedClass
@MethodSource("unleashTestDataSource")
class BeslutterFlytTest(val unleashGateway: KClass<UnleashGateway>) : AbstraktFlytOrkestratorTest(unleashGateway) {

    @Test
    fun `to-trinn og ingen endring i gruppe etter sendt tilbake fra beslutter`() {
        val fom = LocalDate.now()

        val person = TestPersoner.STANDARD_PERSON()
        // Sender inn en søknad
        val (_, behandling) = sendInnFørsteSøknad(
            mottattTidspunkt = fom.atStartOfDay(),
            person = person,
            søknad = TestSøknader.STANDARD_SØKNAD
        )
        behandling.medKontekst {
            assertThat(behandling.typeBehandling()).isEqualTo(TypeBehandling.Førstegangsbehandling)
            assertThat(avklaringsbehovSomMåLøses).isNotEmpty()
            assertThat(behandling.status()).isEqualTo(Status.UTREDES)
        }
            .løsAvklaringsBehov(
                AvklarSykdomLøsning(
                    løsningerForPerioder = listOf(
                        SykdomsvurderingLøsningDto(
                            begrunnelse = "Arbeidsevnen er nedsatt med mer enn halvparten",
                            dokumenterBruktIVurdering = listOf(JournalpostId("12312983")),
                            harSkadeSykdomEllerLyte = true,
                            erSkadeSykdomEllerLyteVesentligdel = true,
                            erNedsettelseIArbeidsevneMerEnnHalvparten = true,
                            erNedsettelseIArbeidsevneMerEnnYrkesskadeGrense = null,
                            harNedsattArbeidsevne = ArbeidsevneNedsattValg.JA,
                            yrkesskadeBegrunnelse = null,
                            fom = fom,
                            tom = null
                        )
                    )
                )
            ).løsBistand(fom)

            .løsRefusjonskrav()
            .løsSykdomsvurderingBrev()
            .bekreftVurderinger()
            .medKontekst {
                // Saken står til en-trinnskontroll hos saksbehandler klar for å bli sendt til beslutter
                assertThat(avklaringsbehovSomMåLøses).isNotEmpty()
                assertThat(avklaringsbehovSomMåLøses).anySatisfy { behov -> assertThat(behov.definisjon).isEqualTo(Definisjon.KVALITETSSIKRING) }
                assertThat(this.behandling.status()).isEqualTo(Status.UTREDES)
            }
            .bekreftVurderinger()
            .kvalitetssikre()
            .løsAvklaringsBehov(
                FastsettBeregningstidspunktLøsning(
                    beregningVurdering = BeregningstidspunktVurderingDto(
                        begrunnelse = "Trenger hjelp fra Nav",
                        nedsattArbeidsevneDato = LocalDate.now(),
                        ytterligereNedsattArbeidsevneDato = null,
                        ytterligereNedsattBegrunnelse = null
                    ),
                ),
            )
            .løsOppholdskrav(fom)
            .løsAndreStatligeYtelser()
            .løsAvklaringsBehov(ForeslåVedtakLøsning())
            .medKontekst {
                // Saken står til To-trinnskontroll hos beslutter
                assertThat(avklaringsbehovSomMåLøses).anySatisfy { assertThat(it.definisjon).isEqualTo(Definisjon.FATTE_VEDTAK) }
                assertThat(this.behandling.status()).isEqualTo(Status.UTREDES)
            }
            .beslutterGodkjennerIkke(underkjennVurderinger = listOf(Definisjon.AVKLAR_SYKDOM))
            .medKontekst {
                assertThat(behandling.status()).isEqualTo(Status.UTREDES)
                assertThat(avklaringsbehovSomMåLøses).allSatisfy { assertThat(it.definisjon).isEqualTo(Definisjon.AVKLAR_SYKDOM) }

            }.løsAvklaringsBehov(
                AvklarSykdomLøsning(
                    løsningerForPerioder = listOf(
                        SykdomsvurderingLøsningDto(
                            begrunnelse = "Er syk nok",
                            dokumenterBruktIVurdering = listOf(JournalpostId("123190923")),
                            harSkadeSykdomEllerLyte = true,
                            erSkadeSykdomEllerLyteVesentligdel = true,
                            erNedsettelseIArbeidsevneMerEnnHalvparten = true,
                            erNedsettelseIArbeidsevneMerEnnYrkesskadeGrense = null,
                            harNedsattArbeidsevne = ArbeidsevneNedsattValg.JA,
                            yrkesskadeBegrunnelse = null,
                            fom = fom,
                            tom = null
                        )
                    )
                ),
                bruker = Bruker("SAKSBEHANDLER")
            )
            .bekreftVurderinger()
            .kvalitetssikre()
            .medKontekst {
                // Saken står til To-trinnskontroll hos beslutter
                assertThat(avklaringsbehovSomMåLøses).anySatisfy { assertThat(it.definisjon).isEqualTo(Definisjon.FATTE_VEDTAK) }
                assertThat(behandling.status()).isEqualTo(Status.UTREDES)
            }
            .fattVedtak()
            .medKontekst {
                //Henter vurder alder-vilkår
                //Assert utfall
                val vilkårsresultat = hentVilkårsresultat(behandlingId = behandling.id)
                val aldersvilkår = vilkårsresultat.finnVilkår(Vilkårtype.ALDERSVILKÅRET)

                assertThat(aldersvilkår.vilkårsperioder())
                    .hasSize(2)
                    .anyMatch { vilkårsperiode -> vilkårsperiode.erOppfylt() }
                    .anyMatch { vilkårsperiode -> !vilkårsperiode.erOppfylt() }

                val sykdomsvilkåret = vilkårsresultat.finnVilkår(Vilkårtype.SYKDOMSVILKÅRET)

                assertThat(sykdomsvilkåret.vilkårsperioder())
                    .allMatch { vilkårsperiode -> vilkårsperiode.erOppfylt() }
            }
    }

    @Test
    fun `er hos beslutter, kommer inn meldekort, skal ikke kaste tilbake til kvalitettsikrer`() {
        val startDato = LocalDate.now()

        val person = TestPersoner.STANDARD_PERSON()
        // Sender inn en søknad
        val (sak, behandling) = sendInnFørsteSøknad(
            mottattTidspunkt = startDato.atStartOfDay(),
            person = person,
            søknad = TestSøknader.STANDARD_SØKNAD
        )
        behandling.medKontekst {
            assertThat(behandling.typeBehandling()).isEqualTo(TypeBehandling.Førstegangsbehandling)
            assertThat(avklaringsbehovSomMåLøses).isNotEmpty()
            assertThat(behandling.status()).isEqualTo(Status.UTREDES)
        }
            .løsSykdom(sak.rettighetsperiode.fom)
            .løsBistand(startDato)
            .løsRefusjonskrav()
            .løsSykdomsvurderingBrev()
            .bekreftVurderinger()
            .medKontekst {
                // Saken står til en-trinnskontroll hos saksbehandler klar for å bli sendt til beslutter
                assertThat(avklaringsbehovSomMåLøses).isNotEmpty()
                assertThat(avklaringsbehovSomMåLøses.map { it.definisjon }).containsExactly(Definisjon.KVALITETSSIKRING)
                assertThat(this.behandling.status()).isEqualTo(Status.UTREDES)
            }
            .bekreftVurderinger()
            .kvalitetssikre()
            .løsBeregningstidspunkt()
            .løsOppholdskrav(startDato)
            .løsAndreStatligeYtelser()
            .løsAvklaringsBehov(ForeslåVedtakLøsning())
            .medKontekst {
                // Saken står til To-trinnskontroll hos beslutter
                assertThat(this.behandling.aktivtSteg()).isEqualTo(StegType.FATTE_VEDTAK)
                assertThat(avklaringsbehovSomMåLøses.map { it.definisjon }).containsExactly(Definisjon.FATTE_VEDTAK)
                assertThat(this.behandling.status()).isEqualTo(Status.UTREDES)
            }

        // Send inn meldekort lager nytt vurderingsbehov
        sak.sendInnMeldekort(mapOf(sak.rettighetsperiode.fom to 5.0))

        behandling.medKontekst {
            assertThat(this.behandling.aktivtSteg()).isEqualTo(StegType.FATTE_VEDTAK)
            assertThat(avklaringsbehovSomMåLøses.map { it.definisjon }).containsExactly(Definisjon.FATTE_VEDTAK)
        }
    }

    @Test
    fun `Når beslutter ikke godkjenner vurdering av samordning skal flyt tilbakeføres`() {
        // Sender inn en søknad
        val mottattTidspunkt = LocalDateTime.now()
        val fom = mottattTidspunkt.toLocalDate()
        val (_, behandling) = sendInnFørsteSøknad(mottattTidspunkt = mottattTidspunkt)

        assertThat(behandling.status()).isEqualTo(Status.UTREDES)

        behandling.løsAvklaringsBehov(
            AvklarSykdomLøsning(
                løsningerForPerioder = listOf(
                    SykdomsvurderingLøsningDto(
                        begrunnelse = "Arbeidsevnen er nedsatt med mer enn halvparten",
                        dokumenterBruktIVurdering = listOf(JournalpostId("1231o9024")),
                        harSkadeSykdomEllerLyte = true,
                        erSkadeSykdomEllerLyteVesentligdel = true,
                        erNedsettelseIArbeidsevneMerEnnHalvparten = true,
                        erNedsettelseIArbeidsevneMerEnnYrkesskadeGrense = null,
                        harNedsattArbeidsevne = ArbeidsevneNedsattValg.JA,
                        yrkesskadeBegrunnelse = null,
                        fom = fom,
                        tom = null
                    )
                )
            )
        ).løsBistand(fom)
            .løsRefusjonskrav()
            .løsSykdomsvurderingBrev()
            .bekreftVurderinger()
            .kvalitetssikre()
            .løsBeregningstidspunkt()
            .løsOppholdskrav(fom)
            .løsAvklaringsBehov(
                AvklarSamordningGraderingLøsning(
                    VurderingerForSamordning(
                        begrunnelse = "Sykepengervurdering",
                        vurderteSamordningerData = listOf(
                            SamordningVurderingData(
                                ytelseType = Ytelse.SYKEPENGER,
                                periode = Periode(
                                    fom = LocalDate.now(),
                                    tom = LocalDate.now().plusDays(5),
                                ),
                                gradering = 50,
                                manuell = true
                            )
                        ),
                    )
                )
            )
            .løsAndreStatligeYtelser()
            .løsAvklaringsBehov(ForeslåVedtakLøsning())
            .beslutterGodkjennerIkke(underkjennVurderinger = listOf(Definisjon.AVKLAR_SAMORDNING_GRADERING))
            .medKontekst {
                assertThat(this.behandling.status()).isEqualTo(Status.UTREDES)
                // Avklar samordning gradering gjenåpnes, behandlingen står i samordning-steget
                assertThat(avklaringsbehovSomMåLøses).anySatisfy { assertThat(it.definisjon).isEqualTo(Definisjon.AVKLAR_SAMORDNING_GRADERING) }
                assertThat(this.behandling.aktivtSteg()).isEqualTo(StegType.SAMORDNING_GRADERING)
            }
    }

    @Test
    fun `aap-1905, regresjonstest - skal ikke lukke ting etter tilbakesending`() {
        // Sender inn en søknad
        val fom = LocalDate.now()
        val (sak, behandling) = sendInnFørsteSøknad(mottattTidspunkt = fom.atStartOfDay())

        assertThat(behandling.status()).isEqualTo(Status.UTREDES)

        behandling.løsSykdom(fom)
            .løsBistand(fom)
            .løsRefusjonskrav()
            .løsSykdomsvurderingBrev()
            .bekreftVurderinger()
            .kvalitetssikre()
            .løsBeregningstidspunkt()

        sak.opprettManuellRevurdering(Vurderingsbehov.SYKDOM_ARBEVNE_BEHOV_FOR_BISTAND)

        behandling.medKontekst {
            assertThat(this.behandling.aktivtSteg()).isEqualTo(StegType.AVKLAR_SYKDOM)
        }

        prosesserBehandling(behandling)
        prosesserBehandling(behandling)

        behandling.medKontekst {
            assertThat(this.behandling.aktivtSteg()).isEqualTo(StegType.AVKLAR_SYKDOM)
        }
    }

    @Test
    fun `endretSidenSist er false når saksbehandler sender inn samme løsning etter retur`() {
        val behandling = sendTilBeslutterOgReturnerSamordning(gradering = 50)

        behandling.løsAvklaringsBehov(samordningLøsning(gradering = 50))

        assertThat(endretSidenSist(behandling, Definisjon.AVKLAR_SAMORDNING_GRADERING)).isFalse()
    }

    @Test
    fun `endretSidenSist er true når saksbehandler endrer løsningen etter retur`() {
        val behandling = sendTilBeslutterOgReturnerSamordning(gradering = 50)

        behandling.løsAvklaringsBehov(samordningLøsning(gradering = 70))

        assertThat(endretSidenSist(behandling, Definisjon.AVKLAR_SAMORDNING_GRADERING)).isTrue()
    }

    @Test
    fun `endretSidenSist er true når sykdomsvurdering endres etter retur`() {
        val fom = LocalDate.now()
        val (_, behandling) = sendInnFørsteSøknad(mottattTidspunkt = fom.atStartOfDay())

        behandling.løsSykdom(fom)
            .løsBistand(fom)
            .løsRefusjonskrav()
            .løsSykdomsvurderingBrev()
            .bekreftVurderinger()
            .kvalitetssikre()
            .løsBeregningstidspunkt()
            .løsOppholdskrav(fom)
            .løsAndreStatligeYtelser()
            .løsAvklaringsBehov(ForeslåVedtakLøsning())
            .beslutterGodkjennerIkke(underkjennVurderinger = listOf(Definisjon.AVKLAR_SYKDOM))
            .løsAvklaringsBehov(
                AvklarSykdomLøsning(
                    løsningerForPerioder = listOf(
                        SykdomsvurderingLøsningDto(
                            begrunnelse = "Endret begrunnelse etter retur",
                            dokumenterBruktIVurdering = listOf(JournalpostId("1231o9024")),
                            harSkadeSykdomEllerLyte = true,
                            erSkadeSykdomEllerLyteVesentligdel = true,
                            erNedsettelseIArbeidsevneMerEnnHalvparten = true,
                            erNedsettelseIArbeidsevneMerEnnYrkesskadeGrense = null,
                            harNedsattArbeidsevne = ArbeidsevneNedsattValg.JA,
                            yrkesskadeBegrunnelse = null,
                            fom = fom,
                            tom = null
                        )
                    )
                )
            )
            .let { assertThat(endretSidenSist(it, Definisjon.AVKLAR_SYKDOM)).isTrue() }
    }

    @Test
    fun `endretSidenSist nullstilles når beslutter returnerer en annen vurdering i neste runde`() {
        val fom = LocalDate.now()
        val behandling = sendTilBeslutterOgReturnerSamordning(gradering = 50)
            .løsAvklaringsBehov(samordningLøsning(gradering = 70))
            .løsAvklaringsBehov(ForeslåVedtakLøsning())
        assertThat(endretSidenSist(behandling, Definisjon.AVKLAR_SAMORDNING_GRADERING)).isTrue()

        behandling.beslutterGodkjennerIkke(underkjennVurderinger = listOf(Definisjon.AVKLAR_SYKDOM))
            .løsSykdom(fom)
            .bekreftVurderinger()

        assertThat(endretSidenSist(behandling, Definisjon.AVKLAR_SAMORDNING_GRADERING)).isFalse()
    }

    private fun sendTilBeslutterOgReturnerSamordning(gradering: Int): Behandling {
        val fom = LocalDate.now()
        val (_, behandling) = sendInnFørsteSøknad(mottattTidspunkt = fom.atStartOfDay())

        return behandling.løsSykdom(fom)
            .løsBistand(fom)
            .løsRefusjonskrav()
            .løsSykdomsvurderingBrev()
            .bekreftVurderinger()
            .kvalitetssikre()
            .løsBeregningstidspunkt()
            .løsOppholdskrav(fom)
            .løsAvklaringsBehov(samordningLøsning(gradering))
            .løsAndreStatligeYtelser()
            .løsAvklaringsBehov(ForeslåVedtakLøsning())
            .beslutterGodkjennerIkke(underkjennVurderinger = listOf(Definisjon.AVKLAR_SAMORDNING_GRADERING))
    }

    private fun samordningLøsning(gradering: Int) = AvklarSamordningGraderingLøsning(
        VurderingerForSamordning(
            begrunnelse = "Sykepengervurdering",
            vurderteSamordningerData = listOf(
                SamordningVurderingData(
                    ytelseType = Ytelse.SYKEPENGER,
                    periode = Periode(fom = LocalDate.now(), tom = LocalDate.now().plusDays(5)),
                    gradering = gradering,
                    manuell = true
                )
            ),
        )
    )

    private fun endretSidenSist(behandling: Behandling, definisjon: Definisjon): Boolean? {
        return dataSource.transaction(readOnly = true) { connection ->
            val repositoryProvider = postgresRepositoryRegistry.provider(connection)
            val avklaringsbehovene = repositoryProvider.provide<AvklaringsbehovRepository>()
                .hentAvklaringsbehovene(behandling.id)
            VurderingEndretService(repositoryProvider).endretSidenSisteBeslutterrunde(
                behandling.id,
                avklaringsbehovene.hentBehovForDefinisjon(definisjon)!!,
                avklaringsbehovene.tidspunktForSisteBeslutterrunde()
            )
        }
    }

}
