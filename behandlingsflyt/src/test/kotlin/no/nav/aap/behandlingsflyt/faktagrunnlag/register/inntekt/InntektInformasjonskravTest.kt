package no.nav.aap.behandlingsflyt.faktagrunnlag.register.inntekt

import no.nav.aap.behandlingsflyt.faktagrunnlag.Faktagrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.Informasjonskrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.Informasjonskrav.Endret.ENDRET
import no.nav.aap.behandlingsflyt.faktagrunnlag.Informasjonskrav.Endret.IKKE_ENDRET
import no.nav.aap.behandlingsflyt.faktagrunnlag.InformasjonskravNavn
import no.nav.aap.behandlingsflyt.faktagrunnlag.InformasjonskravOppdatert
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.underveis.UnderveisGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.aordning.ArbeidsInntektInformasjon
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.aordning.ArbeidsInntektMåned
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.aordning.Inntekt
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.aordning.InntektkomponentenGateway
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.aordning.InntektskomponentData
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.aordning.Virksomhet
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.beregning.BeregningGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.beregning.BeregningstidspunktVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.beregning.ManuellInntektVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.beregning.ÅrsakBeregningstidspunkt
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.beregning.ÅrsakYtterligereNedsatt
import no.nav.aap.behandlingsflyt.help.flytKontekstMedPerioder
import no.nav.aap.behandlingsflyt.help.opprettInMemorySakOgBehandling
import no.nav.aap.behandlingsflyt.help.underveisperiode
import no.nav.aap.behandlingsflyt.kontrakt.behandling.Status.AVSLUTTET
import no.nav.aap.behandlingsflyt.kontrakt.steg.StegType
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.Behandling
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.VurderingsbehovMedPeriode
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.VurderingsbehovOgÅrsak
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.ÅrsakTilOpprettelse
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.VurderingType.FØRSTEGANGSBEHANDLING
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.VurderingType.MELDEKORT
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.VurderingType.REVURDERING
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.Vurderingsbehov
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.Person
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.SakService
import no.nav.aap.behandlingsflyt.test.FakeTidligereVurderinger
import no.nav.aap.behandlingsflyt.test.LokalUnleash
import no.nav.aap.behandlingsflyt.test.august
import no.nav.aap.behandlingsflyt.test.fixedClock
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryBehandlingRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryBehandlingRepository.oppdaterBehandlingStatus
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryBeregningVurderingRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryInformasjonskravRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryInntektGrunnlagRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryManuellInntektGrunnlagRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemorySakRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryUnderveisRepository
import no.nav.aap.behandlingsflyt.test.inmemoryservice.InMemoryBehandlingService
import no.nav.aap.behandlingsflyt.test.januar
import no.nav.aap.behandlingsflyt.test.juli
import no.nav.aap.behandlingsflyt.test.juni
import no.nav.aap.behandlingsflyt.test.september
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Beløp
import no.nav.aap.komponenter.verdityper.Bruker
import no.nav.aap.komponenter.verdityper.Tid
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.tabletest.junit.TableTest
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Year
import java.time.YearMonth
import java.time.Year.of as year

class InntektInformasjonskravTest {
    @Test
    fun `skal ikke sjekke register i førstegangsbehandling hvis beregninggrunnlag mangler`() {
        assertThat(
            InntektInformasjonskrav.erRelevant(
                behandlingId = BehandlingId(0),
                vurderingType = FØRSTEGANGSBEHANDLING,
                fårAvslagEllerIngenBehandlingsgrunnlag = lazy { false },
                beregningGrunnlag = lazy { null },
                inntektGrunnlag = lazy { null },
                forrigeUnderveisGrunnlag = lazy { null },
                forrigeManuellInntektGrunnlag = lazy { null },
                ikkeSjekkInformasjonskravLovvalgMedlemsskapGrunnlag = false,
                sistOppdatert = null,
            )
        ).isFalse
    }

    @Test
    fun `skal sjekke register i førstegangsbehandling hvis inntekt mangler`() {
        assertThat(
            InntektInformasjonskrav.erRelevant(
                behandlingId = BehandlingId(0),
                vurderingType = FØRSTEGANGSBEHANDLING,
                fårAvslagEllerIngenBehandlingsgrunnlag = lazy { false },
                beregningGrunnlag = lazy {
                    beregningGrunnlag(
                        nedsattArbeidsevneEllerStudieevneDato = 5 januar 2025,
                    )
                },
                inntektGrunnlag = lazy { null },
                forrigeUnderveisGrunnlag = lazy { null },
                forrigeManuellInntektGrunnlag = lazy { null },
                ikkeSjekkInformasjonskravLovvalgMedlemsskapGrunnlag = false,
                sistOppdatert = null,
            )
        ).isTrue
    }

    @Test
    fun `skal sjekke register i førstegangsbehandling hvis inntekt er gammel`() {
        assertThat(
            InntektInformasjonskrav.erRelevant(
                behandlingId = BehandlingId(0),
                vurderingType = FØRSTEGANGSBEHANDLING,
                fårAvslagEllerIngenBehandlingsgrunnlag = lazy { false },
                beregningGrunnlag = lazy {
                    beregningGrunnlag(
                        nedsattArbeidsevneEllerStudieevneDato = 5 januar 2025,
                    )
                },
                inntektGrunnlag = lazy { inntektGrunnlag(år = setOf(year(2022), year(2023), year(2024))) },
                forrigeUnderveisGrunnlag = lazy { null },
                forrigeManuellInntektGrunnlag = lazy { null },
                ikkeSjekkInformasjonskravLovvalgMedlemsskapGrunnlag = false,
                sistOppdatert = InformasjonskravOppdatert(
                    behandlingId = BehandlingId(0),
                    navn = InformasjonskravNavn.INNTEKT,
                    oppdatert = instantForDag(4 september 2026),
                    forrigeInput = null,
                    rettighetsperiode = null,
                ),
                clock = Clock.fixed(instantForDag(5 september 2026), Tid.norskTidssone),
            )
        ).isTrue
    }

    @Test
    fun `skal sjekke register i førstegangsbehandling hvis år endrer seg, selv om inntekt er hentet nylig`() {
        assertThat(
            InntektInformasjonskrav.erRelevant(
                behandlingId = BehandlingId(0),
                vurderingType = FØRSTEGANGSBEHANDLING,
                fårAvslagEllerIngenBehandlingsgrunnlag = lazy { false },
                beregningGrunnlag = lazy {
                    beregningGrunnlag(
                        nedsattArbeidsevneEllerStudieevneDato = 5 januar 2024,
                    )
                },
                inntektGrunnlag = lazy { inntektGrunnlag(år = setOf(year(2022), year(2023), year(2024))) },
                forrigeUnderveisGrunnlag = lazy { null },
                forrigeManuellInntektGrunnlag = lazy { null },
                ikkeSjekkInformasjonskravLovvalgMedlemsskapGrunnlag = false,
                sistOppdatert = InformasjonskravOppdatert(
                    behandlingId = BehandlingId(0),
                    navn = InformasjonskravNavn.INNTEKT,
                    oppdatert = instantForDag(4 september 2026),
                    forrigeInput = null,
                    rettighetsperiode = null,
                ),
                clock = Clock.fixed(instantForDag(5 september 2026), Tid.norskTidssone),
            )
        ).isTrue
    }

    @Test
    fun `skal ikke sjekke register i førstegangsbehandling hvis inntekt hentet inn samme kalenderdag`() {
        assertThat(
            InntektInformasjonskrav.erRelevant(
                behandlingId = BehandlingId(0),
                vurderingType = FØRSTEGANGSBEHANDLING,
                fårAvslagEllerIngenBehandlingsgrunnlag = lazy { false },
                beregningGrunnlag = lazy {
                    beregningGrunnlag(
                        nedsattArbeidsevneEllerStudieevneDato = 5 januar 2025,
                    )
                },
                inntektGrunnlag = lazy { inntektGrunnlag(setOf(year(2022), year(2023), year(2024))) },
                forrigeUnderveisGrunnlag = lazy { null },
                forrigeManuellInntektGrunnlag = lazy { null },
                ikkeSjekkInformasjonskravLovvalgMedlemsskapGrunnlag = false,
                sistOppdatert = InformasjonskravOppdatert(
                    behandlingId = BehandlingId(0),
                    navn = InformasjonskravNavn.INNTEKT,
                    oppdatert = instantForDag(5 september 2026),
                    forrigeInput = null,
                    rettighetsperiode = null,
                ),
                clock = Clock.fixed(instantForDag(5 september 2026), Tid.norskTidssone),
            )
        ).isFalse
    }

    @Test
    fun `førstegangsbehandling skal sjekke register hvis forrige behandling ga avslag, selv om den har manuell inntekt registerert`() {
        assertThat(
            InntektInformasjonskrav.erRelevant(
                behandlingId = BehandlingId(1), // revurdering
                vurderingType = FØRSTEGANGSBEHANDLING,
                fårAvslagEllerIngenBehandlingsgrunnlag = lazy { false },
                beregningGrunnlag = lazy {
                    beregningGrunnlag(
                        nedsattArbeidsevneEllerStudieevneDato = 5 januar 2025,
                    )
                },
                inntektGrunnlag = lazy { inntektGrunnlag(år = setOf(year(2022), year(2023), year(2024))) },
                forrigeUnderveisGrunnlag = lazy { null },
                forrigeManuellInntektGrunnlag = lazy {
                    manuellInntektGrunnlag(setOf(year(2022), year(2023), year(2024)))
                },
                ikkeSjekkInformasjonskravLovvalgMedlemsskapGrunnlag = false,
                sistOppdatert = InformasjonskravOppdatert(
                    behandlingId = BehandlingId(0), // forrige behandling
                    navn = InformasjonskravNavn.INNTEKT,
                    oppdatert = instantForDag(5 september 2026),
                    forrigeInput = null,
                    rettighetsperiode = null,
                ),
                clock = Clock.fixed(instantForDag(5 september 2026), Tid.norskTidssone),
            )
        ).isTrue
    }

    @Test
    fun `førstegangsbehandling skal ikke sjekke register hvis forrige behandling har manuell inntekt registerert og er er innvilget`() {
        assertThat(
            InntektInformasjonskrav.erRelevant(
                behandlingId = BehandlingId(1),
                vurderingType = FØRSTEGANGSBEHANDLING,
                fårAvslagEllerIngenBehandlingsgrunnlag = lazy { false },
                beregningGrunnlag = lazy {
                    beregningGrunnlag(
                        nedsattArbeidsevneEllerStudieevneDato = 5 januar 2025,
                    )
                },
                inntektGrunnlag = lazy { inntektGrunnlag(setOf(year(2022), year(2023), year(2024))) },
                forrigeUnderveisGrunnlag = lazy {
                    UnderveisGrunnlag(
                        0L, listOf(
                            underveisperiode(Periode(5 juni 2026, 10 juni 2026))
                        )
                    )
                },
                forrigeManuellInntektGrunnlag = lazy {
                    manuellInntektGrunnlag(setOf(year(2022), year(2023), year(2024)))
                },
                ikkeSjekkInformasjonskravLovvalgMedlemsskapGrunnlag = false,
                sistOppdatert = InformasjonskravOppdatert(
                    behandlingId = BehandlingId(0),
                    navn = InformasjonskravNavn.INNTEKT,
                    oppdatert = instantForDag(5 september 2026),
                    forrigeInput = null,
                    rettighetsperiode = null,
                ),
                clock = Clock.fixed(instantForDag(5 september 2026), Tid.norskTidssone),
            )
        ).isFalse
    }


    @TableTest(
        """    
        Scenario                                   | rett | manuellInntekt
        Rett og manuell inntekt           | true           | true
        Rett og ikke manuell inntekt      | true           | false
        Ikke rett og manuell inntekt      | false           | true
        Ikke rett og ikke manuell inntekt | false           | false
        """
    )
    fun `revurdering skal ikke sjekke register, uavhengig av rett og manuelle inntekter `(
        rett: Boolean,
        manuellInntekt: Boolean
    ) {
        assertThat(
            InntektInformasjonskrav.erRelevant(
                behandlingId = BehandlingId(1),
                vurderingType = REVURDERING,
                fårAvslagEllerIngenBehandlingsgrunnlag = lazy { false },
                beregningGrunnlag = lazy {
                    beregningGrunnlag(
                        nedsattArbeidsevneEllerStudieevneDato = 5 januar 2025,
                    )
                },
                inntektGrunnlag = lazy { inntektGrunnlag(år = setOf(year(2022), year(2023), year(2024))) },
                forrigeUnderveisGrunnlag = lazy {
                    UnderveisGrunnlag(
                        0L, listOfNotNull(
                            underveisperiode(Periode(5 juni 2026, 10 juni 2026)).takeIf { rett }
                        ))
                },
                forrigeManuellInntektGrunnlag = lazy {
                    manuellInntektGrunnlag(setOf(year(2022), year(2023), year(2024))).takeIf { manuellInntekt }
                },
                ikkeSjekkInformasjonskravLovvalgMedlemsskapGrunnlag = false,
                sistOppdatert = InformasjonskravOppdatert(
                    behandlingId = BehandlingId(0), // forrige behandling
                    navn = InformasjonskravNavn.INNTEKT,
                    oppdatert = instantForDag(5 september 2026),
                    forrigeInput = null,
                    rettighetsperiode = null,
                ),
                clock = Clock.fixed(instantForDag(5 september 2026), Tid.norskTidssone),
            )
        ).isFalse
    }

    @TableTest(
        """    
        Scenario                                   | rett | manuellInntekt
        Rett og manuell inntekt           | true           | true
        Rett og ikke manuell inntekt      | true           | false
        Ikke rett og manuell inntekt      | false           | true
        Ikke rett og ikke manuell inntekt | false           | false
        """
    )
    fun `revurdering skal sjekke register hvis relevante år endrer seg`(rett: Boolean, manuellInntekt: Boolean) {
        assertThat(
            InntektInformasjonskrav.erRelevant(
                behandlingId = BehandlingId(1),
                vurderingType = REVURDERING,
                fårAvslagEllerIngenBehandlingsgrunnlag = lazy { false },
                beregningGrunnlag = lazy {
                    beregningGrunnlag(
                        nedsattArbeidsevneEllerStudieevneDato = 5 januar 2024, // trenger da 21-23, men har 22-24 nedenfor
                    )
                },
                inntektGrunnlag = lazy { inntektGrunnlag(år = setOf(year(2022), year(2023), year(2024))) },
                forrigeUnderveisGrunnlag = lazy {
                    UnderveisGrunnlag(
                        0L, listOfNotNull(
                            underveisperiode(Periode(5 juni 2026, 10 juni 2026)).takeIf { rett }
                        ))
                },
                forrigeManuellInntektGrunnlag = lazy {
                    manuellInntektGrunnlag(setOf(year(2022), year(2023), year(2024))).takeIf { manuellInntekt }
                },
                ikkeSjekkInformasjonskravLovvalgMedlemsskapGrunnlag = false,
                sistOppdatert = InformasjonskravOppdatert(
                    behandlingId = BehandlingId(0), // forrige behandling
                    navn = InformasjonskravNavn.INNTEKT,
                    oppdatert = instantForDag(5 september 2026),
                    forrigeInput = null,
                    rettighetsperiode = null,
                ),
                clock = Clock.fixed(instantForDag(5 september 2026), Tid.norskTidssone),
            )
        ).isTrue
    }

    @Test
    fun `meldekort-behandling skal ikke sjekke register`() {
        assertThat(
            InntektInformasjonskrav.erRelevant(
                behandlingId = BehandlingId(1),
                vurderingType = MELDEKORT,
                fårAvslagEllerIngenBehandlingsgrunnlag = lazy { false },
                beregningGrunnlag = lazy {
                    beregningGrunnlag(
                        nedsattArbeidsevneEllerStudieevneDato = 5 januar 2025,
                    )
                },
                inntektGrunnlag = lazy { inntektGrunnlag(år = setOf(year(2022), year(2023), year(2024))) },
                forrigeUnderveisGrunnlag = lazy {
                    UnderveisGrunnlag(
                        0L, listOf(
                            underveisperiode(Periode(5 juni 2026, 10 juni 2026))
                        )
                    )
                },
                forrigeManuellInntektGrunnlag = lazy {
                    manuellInntektGrunnlag(år = setOf(year(2022), year(2023), year(2024)))
                },
                ikkeSjekkInformasjonskravLovvalgMedlemsskapGrunnlag = false,
                sistOppdatert = InformasjonskravOppdatert(
                    behandlingId = BehandlingId(0), // forrige behandling
                    navn = InformasjonskravNavn.INNTEKT,
                    oppdatert = instantForDag(5 september 2026),
                    forrigeInput = null,
                    rettighetsperiode = null,
                ),
                clock = Clock.fixed(instantForDag(5 september 2026), Tid.norskTidssone),
            )
        ).isFalse
    }

    @Test
    fun `flyt som går gjennom alle vanlige situasjoner for en sak`() {
        val (sak, førstegangsbehandling) = opprettInMemorySakOgBehandling()

        lagreBeregningstidspunkt(førstegangsbehandling.id, 1 januar 2026)
        poppGateway.response = setOf(
            InntektPerÅrFraRegister(year(2025), Beløp(1_200)),
            InntektPerÅrFraRegister(year(2024), Beløp(2_400)),
            InntektPerÅrFraRegister(year(2023), Beløp(3_600)),
        )

        kjørInformasjonskrav(førstegangsbehandling, fixedClock(5 juli 2026)).also {
            assertThat(it).isEqualTo(ENDRET)
        }

        InMemoryInntektGrunnlagRepository.hent(førstegangsbehandling.id).also {
            assertThat(it.inntekter).isEqualTo(
                setOf(
                    InntektPerÅr(2025, Beløp(1_200)),
                    InntektPerÅr(2024, Beløp(2_400)),
                    InntektPerÅr(2023, Beløp(3_600)),
                )
            )
            assertThat(it.årMedRapportertMånedsinntekt()).isEqualTo(setOf(year(2025), year(2024), year(2023)))
        }

        // Registerene endrer seg, men informasjonskravet blir ikke kjørt fordi det
        // allerede har kjørt denne kalenderdagen
        poppGateway.response = setOf(
            InntektPerÅrFraRegister(year(2025), Beløp(600)), // var 1_200
            InntektPerÅrFraRegister(year(2024), Beløp(2_400)),
            InntektPerÅrFraRegister(year(2023), Beløp(3_600)),
        )

        kjørInformasjonskrav(førstegangsbehandling, fixedClock(5 juli 2026)).also {
            assertThat(it).isNull()
        }
        InMemoryInntektGrunnlagRepository.hent(førstegangsbehandling.id).also {
            // Inntekt for 2025 er nå utdatert i forhold til register
            assertThat(it.inntekter).isEqualTo(
                setOf(
                    InntektPerÅr(2025, Beløp(1200)),
                    InntektPerÅr(2024, Beløp(2400)),
                    InntektPerÅr(2023, Beløp(3600)),
                )
            )
            assertThat(it.årMedRapportertMånedsinntekt()).isEqualTo(setOf(year(2025), year(2024), year(2023)))
        }

        // men kjører vi neste dag, så vil vi hente oppdaterte opplysninger
        kjørInformasjonskrav(førstegangsbehandling, fixedClock(6 juli 2026)).also {
            assertThat(it).isEqualTo(ENDRET)
        }
        InMemoryInntektGrunnlagRepository.hent(førstegangsbehandling.id).also {
            // inntekten for 2025 er nå oppdatert
            assertThat(it.inntekter).isEqualTo(
                setOf(
                    InntektPerÅr(2025, Beløp(600)),
                    InntektPerÅr(2024, Beløp(2400)),
                    InntektPerÅr(2023, Beløp(3600))
                )
            )
            assertThat(it.årMedRapportertMånedsinntekt()).isEqualTo(setOf(year(2025), year(2024), year(2023)))
        }

        // kjører vi så informasjonskravet neste dag, så er det ingen endring
        kjørInformasjonskrav(førstegangsbehandling, fixedClock(7 juli 2026)).also {
            assertThat(it).isEqualTo(IKKE_ENDRET)
        }
        InMemoryInntektGrunnlagRepository.hent(førstegangsbehandling.id).also {
            // ingen endring fra forrige sjekk
            assertThat(it.inntekter).isEqualTo(
                setOf(
                    InntektPerÅr(2025, Beløp(600)),
                    InntektPerÅr(2024, Beløp(2400)),
                    InntektPerÅr(2023, Beløp(3600))
                )
            )
            assertThat(it.årMedRapportertMånedsinntekt()).isEqualTo(setOf(year(2025), year(2024), year(2023)))
        }

        // Bruker får avslag på førstegangsbehandlingen, men søker på nytt senere, og da har inntekter også endret seg.
        // Siden forrige behandling ikke en innvilgelse, så henter vi inntekter på nytt.
        oppdaterBehandlingStatus(førstegangsbehandling.id, AVSLUTTET)
        val andrebehandling = InMemoryBehandlingService.finnEllerOpprettOrdinærBehandling(
            sak.id, VurderingsbehovOgÅrsak(
                vurderingsbehov = listOf(VurderingsbehovMedPeriode(Vurderingsbehov.MOTTATT_SØKNAD)),
                årsak = ÅrsakTilOpprettelse.SØKNAD,
            )
        )
        poppGateway.response = setOf(
            InntektPerÅrFraRegister(year(2025), Beløp(1_200)), // var 600
            InntektPerÅrFraRegister(year(2024), Beløp(2_400)),
            InntektPerÅrFraRegister(year(2023), Beløp(3_600)),
        )


        kjørInformasjonskrav(andrebehandling, fixedClock(1 august 2026)).also {
            assertThat(it).isEqualTo(ENDRET)
        }
        InMemoryInntektGrunnlagRepository.hent(andrebehandling.id).also {
            // 2025 er endret fra 600 til 1200
            assertThat(it.inntekter).isEqualTo(
                setOf(
                    InntektPerÅr(2025, Beløp(1200)),
                    InntektPerÅr(2024, Beløp(2400)),
                    InntektPerÅr(2023, Beløp(3600))
                )
            )
            assertThat(it.årMedRapportertMånedsinntekt()).isEqualTo(setOf(year(2025), year(2024), year(2023)))
        }

        // Vi fullfører revurderingen med en innvilgelse. Det betyr at senere behandlinger ikke skal hente register-opplysninger.
        InMemoryUnderveisRepository.lagre(
            andrebehandling.id,
            listOf(underveisperiode(sak.rettighetsperiode)),
            object : Faktagrunnlag {})
        oppdaterBehandlingStatus(andrebehandling.id, AVSLUTTET)

        // Lignet inntekt endrer seg i registeret, men hverken meldekort-behandlinger eller andre revurderinger blir påvirket.
        poppGateway.response = setOf(
            InntektPerÅrFraRegister(year(2025), Beløp(600)), // var 1_200
            InntektPerÅrFraRegister(year(2024), Beløp(2_400)),
            InntektPerÅrFraRegister(year(2023), Beløp(3_600)),
        )

        val tredjebehandling = InMemoryBehandlingService.finnEllerOpprettOrdinærBehandling(
            sak.id, VurderingsbehovOgÅrsak(
                vurderingsbehov = listOf(VurderingsbehovMedPeriode(Vurderingsbehov.MOTTATT_SØKNAD)),
                årsak = ÅrsakTilOpprettelse.SØKNAD,
            )
        )
        kjørInformasjonskrav(tredjebehandling, fixedClock(1 august 2026)).also {
            assertThat(it).isNull()
        }
        oppdaterBehandlingStatus(tredjebehandling.id, AVSLUTTET)

        val fjerdebehandling = InMemoryBehandlingService.finnEllerOpprettOrdinærBehandling(
            sak.id, VurderingsbehovOgÅrsak(
                vurderingsbehov = listOf(VurderingsbehovMedPeriode(Vurderingsbehov.SYKDOM_ARBEVNE_BEHOV_FOR_BISTAND)),
                årsak = ÅrsakTilOpprettelse.MANUELL_OPPRETTELSE,
            )
        )
        kjørInformasjonskrav(fjerdebehandling, fixedClock(1 august 2026)).also {
            assertThat(it).isNull()
        }
        oppdaterBehandlingStatus(fjerdebehandling.id, AVSLUTTET)

        InMemoryInntektGrunnlagRepository.hent(fjerdebehandling.id).also {
            assertThat(it.inntekter).isEqualTo(
                setOf(
                    InntektPerÅr(2025, Beløp(1200)), // de to forrige behandlingene har ikke oppdatert, for det ligger 600 i popp
                    InntektPerÅr(2024, Beløp(2400)),
                    InntektPerÅr(2023, Beløp(3600))
                )
            )
            assertThat(it.årMedRapportertMånedsinntekt()).isEqualTo(setOf(year(2025), year(2024), year(2023)))
        }

        // Men hvis en revurdering endrer året arbeidsevnen ble nedsatt, så vil vi allikevel hente opplysninger fra popp
        val femtebehandling = InMemoryBehandlingService.finnEllerOpprettOrdinærBehandling(
            sak.id, VurderingsbehovOgÅrsak(
                vurderingsbehov = listOf(VurderingsbehovMedPeriode(Vurderingsbehov.SYKDOM_ARBEVNE_BEHOV_FOR_BISTAND)),
                årsak = ÅrsakTilOpprettelse.MANUELL_OPPRETTELSE,
            )
        )
        lagreBeregningstidspunkt(femtebehandling.id, 4 august 2025) // var 2026
        poppGateway.response = setOf(
            InntektPerÅrFraRegister(year(2024), Beløp(2_400)),
            InntektPerÅrFraRegister(year(2023), Beløp(3_600)),
            InntektPerÅrFraRegister(year(2022), Beløp(4_800)),
        )

        kjørInformasjonskrav(femtebehandling, fixedClock(1 august 2026)).also {
            assertThat(it).isEqualTo(ENDRET)
        }
        InMemoryInntektGrunnlagRepository.hent(femtebehandling.id).also {
            assertThat(it.inntekter).isEqualTo(
                setOf(
                    InntektPerÅr(2024, Beløp(2_400)),
                    InntektPerÅr(2023, Beløp(3_600)),
                    InntektPerÅr(2022, Beløp(4_800)),
                )
            )
            assertThat(it.årMedRapportertMånedsinntekt()).isEqualTo(setOf(year(2024), year(2023), year(2022)))
        }
    }

    private fun kjørInformasjonskrav(
        behandling: Behandling,
        clock: Clock,
    ): Informasjonskrav.Endret? {
        val kontekst = flytKontekstMedPerioder {
            this.behandling = behandling
        }
        val sistKjørt =
            InMemoryInformasjonskravRepository.hentOppdateringer(kontekst.sakId, listOf(informasjonskrav.navn))
                .singleOrNull()
        return if (informasjonskrav.erRelevant(kontekst, StegType.MANGLENDE_LIGNING, sistKjørt, clock)) {
            val input = informasjonskrav.klargjør(kontekst)
            InMemoryInformasjonskravRepository.registrerOppdateringer(
                sakId = kontekst.sakId,
                behandlingId = kontekst.behandlingId,
                informasjonskrav = mapOf(informasjonskrav.navn to input),
                oppdatert = Instant.now(clock),
                rettighetsperiode = Periode(1 januar 2020, 2 januar 2020),
            )
            informasjonskrav.oppdater(input, informasjonskrav.hentData(input), kontekst)
        } else
            null
    }

    private fun lagreBeregningstidspunkt(
        behandlingId: BehandlingId,
        nedsattDato: LocalDate,
    ) {
        InMemoryBeregningVurderingRepository.lagre(
            behandlingId, BeregningstidspunktVurdering(
                begrunnelse = "...",
                nedsattArbeidsevneEllerStudieevneDato = nedsattDato,
                ytterligereNedsattBegrunnelse = "...",
                ytterligereNedsattArbeidsevneDato = nedsattDato,
                vurdertAv = Bruker("..."),
            )
        )
    }

    private val poppGateway = object : InntektRegisterGateway {
        lateinit var response: Set<InntektPerÅrFraRegister>
        var antallKall = 0
            private set

        override fun innhent(
            person: Person,
            år: Set<Year>
        ): Set<InntektPerÅrFraRegister> {
            antallKall++
            return response
        }
    }

    private val aInntektGateway = object : InntektkomponentenGateway {
        var antallKall = 0
            private set
        val response: List<ArbeidsInntektMåned>
            get() = poppGateway.response.flatMap {
                (1..12).map { måned ->
                    ArbeidsInntektMåned(
                        årMåned = it.år.atMonth(måned),
                        arbeidsInntektInformasjon = ArbeidsInntektInformasjon(
                            inntektListe = listOf(Inntekt(
                                beløp = it.beløp.verdi.divide(BigDecimal(12), 0, RoundingMode.HALF_UP).toDouble(),
                                opptjeningsland = null,
                                skattemessigBosattLand = null,
                                opptjeningsperiodeFom = null,
                                opptjeningsperiodeTom = null,
                                virksomhet = Virksomhet("0".repeat(9)),
                                beskrivelse = null,
                            )),
                        ),
                    )
                }
            }

        override fun hentAInntekt(
            fnr: String,
            fom: YearMonth,
            tom: YearMonth
        ): InntektskomponentData {
            antallKall++
            return InntektskomponentData(response)
        }
    }

    private val informasjonskrav = InntektInformasjonskrav(
        sakService = SakService(InMemorySakRepository, InMemoryBehandlingRepository),
        inntektGrunnlagRepository = InMemoryInntektGrunnlagRepository,
        manuellInntektGrunnlagRepository = InMemoryManuellInntektGrunnlagRepository,
        underveisRepository = InMemoryUnderveisRepository,
        beregningVurderingRepository = InMemoryBeregningVurderingRepository,
        inntektRegisterGateway = poppGateway,
        inntektkomponentenGateway = aInntektGateway,
        tidligereVurderinger = FakeTidligereVurderinger(),
        unleashGateway = LokalUnleash,
    )

}

/* konstruktør for enkle beregningsgrunnlag */
fun beregningGrunnlag(
    nedsattArbeidsevneEllerStudieevneDato: LocalDate,
    ytterligereNedsattArbeidsevneDato: LocalDate? = null,
    årsak: ÅrsakBeregningstidspunkt? = ÅrsakBeregningstidspunkt.KRAVDATO,
    ytterligereNedsattÅrsak: ÅrsakYtterligereNedsatt? = ÅrsakYtterligereNedsatt.KRAVDATO.takeIf { ytterligereNedsattArbeidsevneDato != null },
) = BeregningGrunnlag(
    tidspunktVurdering = BeregningstidspunktVurdering(
        begrunnelse = "Begrunnelse for beregningstidspunkt",
        nedsattArbeidsevneEllerStudieevneDato = nedsattArbeidsevneEllerStudieevneDato,
        ytterligereNedsattBegrunnelse = "Begrunnelse for ytterligere nedsatt".takeIf { ytterligereNedsattArbeidsevneDato != null },
        ytterligereNedsattArbeidsevneDato = ytterligereNedsattArbeidsevneDato,
        vurdertAv = Bruker("Z00000"),
        vurdertTidspunkt = LocalDateTime.now(),
        årsak = årsak,
        ytterligereNedsattÅrsak = ytterligereNedsattÅrsak,
    ),
    yrkesskadeBeløpVurdering = null,
)

private fun inntektGrunnlag(
    år: Set<Year>,
) = InntektGrunnlag(
    inntekter = år.map { InntektPerÅr(it, Beløp(300_000)) }.toSet(),
    inntektPerMåned = emptySet(),
)

private fun manuellInntektVurdering(
    år: Year,
) = ManuellInntektVurdering(
    år = år,
    begrunnelse = "Mangler ligning",
    belop = Beløp(300_000),
    vurdertAv = Bruker("saksbehandler"),
)

private fun manuellInntektGrunnlag(år: Set<Year>) = ManuellInntektGrunnlag(
    manuelleInntekter = år.map { manuellInntektVurdering(it) }.toSet(),
)

fun instantForDag(localDate: LocalDate): Instant =
    localDate.atStartOfDay().atZone(Tid.norskTidssone).toInstant()