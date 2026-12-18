package no.nav.aap.behandlingsflyt.repository.faktagrunnlag.delvurdering.underveis

import no.nav.aap.behandlingsflyt.behandling.underveis.regler.Kvote
import no.nav.aap.behandlingsflyt.faktagrunnlag.Faktagrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.underveis.ArbeidsGradering
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.underveis.Konsekvens
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.underveis.UnderveisGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.underveis.UnderveisRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.underveis.Underveisperiode
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.underveis.UnderveisÅrsak
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.ApplikasjonsVersjon
import no.nav.aap.behandlingsflyt.integrasjon.unleash.UnleashGatewayImpl
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.SakId
import no.nav.aap.behandlingsflyt.unleash.BehandlingsflytFeature
import no.nav.aap.behandlingsflyt.unleash.UnleashGateway
import no.nav.aap.komponenter.dbconnect.DBConnection
import no.nav.aap.komponenter.dbconnect.Row
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Dagsatser
import no.nav.aap.komponenter.verdityper.Beløp
import no.nav.aap.komponenter.verdityper.Prosent
import no.nav.aap.komponenter.verdityper.Tid
import no.nav.aap.komponenter.verdityper.TimerArbeid
import no.nav.aap.lookup.repository.Factory
import org.slf4j.LoggerFactory
import java.time.LocalDate

class UnderveisRepositoryImpl(
    private val connection: DBConnection,
    private val unleashGateway: UnleashGateway = UnleashGatewayImpl
) : UnderveisRepository {

    private val log = LoggerFactory.getLogger(javaClass)

    companion object : Factory<UnderveisRepositoryImpl> {
        override fun konstruer(connection: DBConnection): UnderveisRepositoryImpl {
            return UnderveisRepositoryImpl(connection)
        }
    }

    override fun hent(behandlingId: BehandlingId): UnderveisGrunnlag {
        return requireNotNull(hentHvisEksisterer(behandlingId)) { "Fant ikke underveisgrunnlag for behandlingId=$behandlingId" }
    }

    override fun hentHvisEksisterer(behandlingId: BehandlingId): UnderveisGrunnlag? {
        val query = """
            SELECT ug.id AS grunnlag_id, up.*
            FROM UNDERVEIS_GRUNNLAG ug
            LEFT JOIN UNDERVEIS_PERIODER ups ON ug.perioder_id = ups.id
            LEFT JOIN UNDERVEIS_PERIODE up ON up.perioder_id = ups.id
            WHERE ug.behandling_id = ?
              AND ug.aktiv = true
            ORDER BY up.periode
        """.trimIndent()

        val backfillStansOpphorEnabled = unleashGateway.isEnabled(BehandlingsflytFeature.BackfillStansOpphor)

        val rows = connection.queryList(query) {
            setParams {
                setLong(1, behandlingId.toLong())
            }
            setRowMapper { row ->
                row.getLong("grunnlag_id") to mapPeriode(row, backfillStansOpphorEnabled)
            }
        }

        if (rows.isEmpty()) return null

        val grunnlagId = rows.first().first
        val perioder = rows.mapNotNull { it.second }
        return UnderveisGrunnlag(grunnlagId, perioder)
    }

    override fun hentBulk(behandlingIds: List<BehandlingId>): Map<BehandlingId, UnderveisGrunnlag> {
        if (behandlingIds.isEmpty()) return emptyMap()

        val query = """
            SELECT ug.id AS grunnlag_id, ug.behandling_id, up.*
            FROM UNDERVEIS_GRUNNLAG ug
            LEFT JOIN UNDERVEIS_PERIODER ups ON ug.perioder_id = ups.id
            LEFT JOIN UNDERVEIS_PERIODE up ON up.perioder_id = ups.id
            WHERE ug.behandling_id = ANY(?)
              AND ug.aktiv = true
            ORDER BY ug.behandling_id, up.periode
        """.trimIndent()

        val backfillStansOpphorEnabled = unleashGateway.isEnabled(BehandlingsflytFeature.BackfillStansOpphor)

        val rows = connection.queryList(query) {
            setParams {
                setLongArray(1, behandlingIds.map { it.toLong() })
            }
            setRowMapper { row ->
                BehandlingId(row.getLong("behandling_id")) to
                        (row.getLong("grunnlag_id") to mapPeriode(row, backfillStansOpphorEnabled))
            }
        }

        return rows
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, grunnlagOgPerioder) ->
                val grunnlagId = grunnlagOgPerioder.first().first
                val perioder = grunnlagOgPerioder.mapNotNull { it.second }
                UnderveisGrunnlag(grunnlagId, perioder)
            }
    }

    override fun harRett(behandlingId: BehandlingId): Boolean {
        return harRettForBehandlinger(listOf(behandlingId))[behandlingId] ?: false
    }

    override fun harRettForBehandlinger(behandlingIds: List<BehandlingId>): Map<BehandlingId, Boolean> {
        if (behandlingIds.isEmpty()) return emptyMap()

        val backfillStansOpphorEnabled = unleashGateway.isEnabled(BehandlingsflytFeature.BackfillStansOpphor)
        val avslagsårsakerMedReduksjon = UnderveisÅrsak.entries
            .filter { it.konsekvens == Konsekvens.REDUKSJON }
            .map { it.name }

        val rettighetsbetingelse = if (backfillStansOpphorEnabled) {
            "(up.utfall = 'OPPFYLT' OR up.avslagsarsak = ANY(?::text[]))"
        } else {
            "up.utfall = 'OPPFYLT'"
        }
        val query = """
            SELECT ug.behandling_id,
                   EXISTS (
                       SELECT 1
                       FROM underveis_periode up
                       WHERE up.perioder_id = ug.perioder_id
                         AND up.rettighetstype IS NOT NULL
                         AND $rettighetsbetingelse
                   ) AS har_rett
            FROM underveis_grunnlag ug
            WHERE ug.behandling_id = ANY(?)
              AND ug.aktiv = true
        """.trimIndent()

        return connection.queryList(query) {
            setParams {
                if (backfillStansOpphorEnabled) {
                    setArray(1, avslagsårsakerMedReduksjon)
                    setLongArray(2, behandlingIds.map { it.toLong() })
                } else {
                    setLongArray(1, behandlingIds.map { it.toLong() })
                }
            }
            setRowMapper {
                BehandlingId(it.getLong("behandling_id")) to it.getBoolean("har_rett")
            }
        }.toMap()
    }

    private fun mapPeriode(it: Row, backfillStansOpphorEnabled: Boolean): Underveisperiode? {
        if (it.getStringOrNull("utfall") == null) return null

        val antallTimer = it.getBigDecimal("timer_arbeid")
        val graderingProsent = it.getInt("gradering")
        val andelArbeidsevne = it.getInt("andel_arbeidsevne")
        val andelArbeid = it.getIntOrNull("andel_arbeid")

        val arbeidsGradering = ArbeidsGradering(
            totaltAntallTimer = TimerArbeid(antallTimer),
            // Bruk lagret andelArbeid når tilgjengelig. Eldre rader mangler feltet (NULL),
            // og faller tilbake på tidligere utledning for bakoverkompatibilitet.
            andelArbeid = andelArbeid?.let { verdi -> Prosent(verdi) }
                ?: Prosent.`100_PROSENT`.minus(Prosent(graderingProsent)),
            fastsattArbeidsevne = Prosent(andelArbeidsevne),
            gradering = Prosent(graderingProsent),
            opplysningerMottatt = it.getLocalDateOrNull("meldekort_mottatt"),
        )

        return Underveisperiode(
            periode = it.getPeriode("periode"),
            meldePeriode = it.getPeriode("meldeperiode"),
            utfall = it.getEnum("utfall"),
            rettighetsType = it.getEnumOrNull("rettighetstype"),
            avslagsårsak = it.getEnumOrNull("avslagsarsak"),
            grenseverdi = Prosent(it.getInt("grenseverdi")),
            arbeidsgradering = arbeidsGradering,
            trekk = Dagsatser(it.getInt("trekk_dagsatser")),
            brukerAvKvoter = it.getArray("bruker_av_kvoter", String::class).map { Kvote.valueOf(it) }.toSet(),
            institusjonsoppholdReduksjon = Prosent(it.getInt("institusjonsoppholdreduksjon")),
            meldepliktStatus = it.getEnumOrNull("meldeplikt_status"),
            meldepliktGradering = it.getIntOrNull("meldeplikt_gradering")?.let { Prosent(it) },
            backFillStansOpphorEnabled = backfillStansOpphorEnabled,
            meldedato = it.getLocalDateOrNull("meldedato"),
        )
    }


    override fun lagre(
        behandlingId: BehandlingId,
        underveisperioder: List<Underveisperiode>,
        input: Faktagrunnlag
    ) {
        val eksisterendeGrunnlag = hentHvisEksisterer(behandlingId)
        val eksisterendePerioder = eksisterendeGrunnlag?.perioder.orEmpty()

        if (eksisterendePerioder != underveisperioder) {
            if (eksisterendeGrunnlag != null) {
                deaktiverGrunnlag(behandlingId)
            }

            lagreNyttGrunnlag(behandlingId, underveisperioder, input)
        }
    }

    override fun hentSakerForGRegulering(datoForGJustering: LocalDate, nyttGrunnbeløp: Beløp): Set<SakId> {
        // Plukker saker der tilkjent ytelse bruker gammelt grunnbeløp, i to scenarioer:
        // 1. OPPFYLT underveisperiode inneholder G-justeringsdatoen (inkl. saker uten TY ennå)
        // 2. Ytelse var pauset på G-justeringsdatoen, gjenopptas i G-justeringsåret med gammelt grunnbeløp i TY
        // Saker som allerede er G-regulert (riktig grunnbeløp i TY) ekskluderes.
        val query = """
            SELECT DISTINCT gvb.sak_id as sakId
            FROM underveis_grunnlag ug
                JOIN underveis_periode up ON ug.perioder_id = up.perioder_id
                JOIN gjeldende_vedtatte_behandlinger gvb ON gvb.behandling_id = ug.behandling_id
                LEFT JOIN tilkjent_ytelse ty ON ty.behandling_id = ug.behandling_id AND ty.aktiv = TRUE
                LEFT JOIN tilkjent_periode tp
                    ON tp.tilkjent_ytelse_id = ty.id
                    AND tp.periode && daterange(?::date, ?::date, '[)')
            WHERE ug.aktiv = true
                AND up.utfall = 'OPPFYLT'
                AND (
                    (up.periode @> ?::date AND (tp.grunnbelop IS NULL OR tp.grunnbelop <> ?))
                    OR
                    (ty.id IS NOT NULL AND up.periode && daterange(?::date, ?::date, '[)') AND (tp.grunnbelop IS NULL OR tp.grunnbelop <> ?))
                );
        """.trimIndent()

        return connection.queryList(query) {
            setParams {
                setLocalDate(1, datoForGJustering)
                setLocalDate(2, datoForGJustering.plusYears(1))
                setLocalDate(3, datoForGJustering)
                setBigDecimal(4, nyttGrunnbeløp.verdi())
                setLocalDate(5, datoForGJustering)
                setLocalDate(6, datoForGJustering.plusYears(1))
                setBigDecimal(7, nyttGrunnbeløp.verdi())
            }
            setRowMapper {
                SakId(it.getLong("sakId"))
            }
        }.toSet()
    }

    override fun hentUbesvarteMeldeperioderForDollyJobb(
        sakIds: List<SakId>,
        idag: LocalDate
    ): Map<SakId, List<Periode>> {
        if (sakIds.isEmpty()) return emptyMap()

        val query = """
            SELECT DISTINCT gvb.sak_id, up.meldeperiode
            FROM underveis_grunnlag ug
                JOIN underveis_periode up ON ug.perioder_id = up.perioder_id
                JOIN gjeldende_vedtatte_behandlinger gvb ON gvb.behandling_id = ug.behandling_id
            WHERE ug.aktiv = true
                AND up.meldeplikt_status IN ('IKKE_MELDT_SEG', 'FØR_VEDTAK')
                AND upper(up.meldeperiode) <= ?
                AND gvb.sak_id = ANY(?)
        """.trimIndent()

        return connection.queryList(query) {
            setParams {
                setLocalDate(1, idag.plusDays(1))
                setLongArray(2, sakIds.map { it.toLong() })
            }
            setRowMapper {
                val sakId = SakId(it.getLong("sak_id"))
                val meldeperiode = it.getPeriode("meldeperiode")
                sakId to meldeperiode
            }
        }.groupBy({ it.first }, { it.second })
    }

    override fun hentSakerMedSisteUnderveisperiodeFørDato(sisteUnderveisDato: LocalDate): Set<SakId> {
        val query = """
            WITH siste_underveisperiode AS (SELECT ug.behandling_id, max(upper(periode)) - 1 AS siste_dato
                FROM underveis_grunnlag ug
                    JOIN underveis_periode on ug.perioder_id = underveis_periode.perioder_id
                    JOIN underveis_perioder on underveis_periode.perioder_id = underveis_perioder.id
                    JOIN gjeldende_vedtatte_behandlinger gvb ON gvb.behandling_id = ug.behandling_id
                WHERE ug.aktiv = true
                GROUP BY ug.behandling_id
            )
            SELECT s.id as sakId FROM siste_underveisperiode sup
                JOIN behandling b ON sup.behandling_id = b.id
                JOIN sak s ON b.sak_id = s.id
            WHERE sup.siste_dato <= ? AND upper(s.rettighetsperiode) >= ?;
        """.trimIndent()

        return connection.queryList(query) {
            setParams {
                setLocalDate(1, sisteUnderveisDato)
                setLocalDate(2, Tid.MAKS)
            }
            setRowMapper {
                SakId(it.getLong("sakId"))
            }
        }.toSet()
    }

    override fun slett(behandlingId: BehandlingId) {

        val sporingIds = getSporingIds(behandlingId)
        val periodeIds = getPerioderIds(behandlingId)
        val deletedRows = connection.executeReturnUpdated(
            """
            delete from underveis_grunnlag where behandling_id = ?; 
            delete from underveis_periode where perioder_id = ANY(?::bigint[]);
            delete from underveis_perioder where id = ANY(?::bigint[]);
            delete from underveis_sporing where id = ANY(?::bigint[]);
          
        """.trimIndent()
        ) {
            setParams {
                setLong(1, behandlingId.id)
                setLongArray(2, periodeIds)
                setLongArray(3, periodeIds)
                setLongArray(4, sporingIds)
            }
        }
        log.info("Slettet $deletedRows rader fra underveis_grunnlag")
    }

    private fun getSporingIds(behandlingId: BehandlingId): List<Long> = connection.queryList(
        """
                    SELECT sporing_id
                    FROM underveis_grunnlag
                    WHERE behandling_id = ? AND sporing_id is not null
                 
                """.trimIndent()
    ) {
        setParams { setLong(1, behandlingId.id) }
        setRowMapper { row ->
            row.getLong("sporing_id")
        }
    }

    private fun getPerioderIds(behandlingId: BehandlingId): List<Long> = connection.queryList(
        """
                    SELECT perioder_id
                    FROM underveis_grunnlag
                    WHERE behandling_id = ?
                 
                """.trimIndent()
    ) {
        setParams { setLong(1, behandlingId.id) }
        setRowMapper { row ->
            row.getLong("perioder_id")
        }
    }

    private fun lagreNyttGrunnlag(
        behandlingId: BehandlingId,
        underveisperioder: List<Underveisperiode>,
        input: Faktagrunnlag
    ) {
        val meldekorteneQuery = """
            INSERT INTO UNDERVEIS_PERIODER DEFAULT VALUES
            """.trimIndent()
        val perioderId = connection.executeReturnKey(meldekorteneQuery)

        val query = """
            INSERT INTO UNDERVEIS_PERIODE (perioder_id, periode, utfall, rettighetstype, avslagsarsak,
                                           grenseverdi, timer_arbeid, gradering, meldeperiode, trekk_dagsatser,
                                           andel_arbeidsevne, bruker_av_kvoter, institusjonsoppholdreduksjon,
                                           meldeplikt_status, meldekort_mottatt, meldeplikt_gradering,
                                           andel_arbeid, meldedato)
            VALUES (?, ?::daterange, ?, ?, ?, ?, ?, ?, ?::daterange, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """.trimIndent()
        connection.executeBatch(query, underveisperioder) {
            setParams { periode ->
                setLong(1, perioderId)
                setPeriode(2, periode.periode)
                setEnumName(3, periode.utfall)
                setEnumName(4, periode.rettighetsType)
                setEnumName(5, periode.avslagsårsak)
                setInt(6, periode.grenseverdi.prosentverdi())
                setBigDecimal(7, periode.arbeidsgradering.totaltAntallTimer.antallTimer)
                setInt(8, periode.arbeidsgradering.gradering.prosentverdi())
                setPeriode(9, periode.meldePeriode)
                setInt(10, periode.trekk.antall)
                setInt(11, periode.arbeidsgradering.fastsattArbeidsevne.prosentverdi())
                setArray(12, periode.brukerAvKvoter.map { it.name })
                setInt(13, periode.institusjonsoppholdReduksjon.prosentverdi())
                setEnumName(14, periode.meldepliktStatus)
                setLocalDate(15, periode.arbeidsgradering.opplysningerMottatt)
                setInt(16, periode.meldepliktGradering?.prosentverdi())
                setInt(17, periode.arbeidsgradering.andelArbeid.prosentverdi())
                setLocalDate(18, periode.meldedato)
            }
        }


        val sporingQuery = """
            INSERT INTO UNDERVEIS_SPORING (FAKTAGRUNNLAG, VERSJON) VALUES (?, ?)
            """.trimIndent()
        val sporingId = connection.executeReturnKey(sporingQuery) {
            setParams {
                setString(1, input.hent())
                setString(2, ApplikasjonsVersjon.versjon)
            }
        }

        val grunnlagQuery = """
            INSERT INTO UNDERVEIS_GRUNNLAG (behandling_id, perioder_id, sporing_id) VALUES (?, ?, ?)
        """.trimIndent()
        connection.execute(grunnlagQuery) {
            setParams {
                setLong(1, behandlingId.toLong())
                setLong(2, perioderId)
                setLong(3, sporingId)
            }
        }
    }

    private fun deaktiverGrunnlag(behandlingId: BehandlingId) {
        connection.execute("UPDATE UNDERVEIS_GRUNNLAG set aktiv = false WHERE behandling_id = ? and aktiv = true") {
            setParams {
                setLong(1, behandlingId.toLong())
            }
            setResultValidator { require(it == 1) }
        }
    }

    override fun kopier(fraBehandling: BehandlingId, tilBehandling: BehandlingId) {
        val eksisterendeGrunnlag = hentHvisEksisterer(fraBehandling)
        if (eksisterendeGrunnlag == null) {
            return
        }
        val query = """
            INSERT INTO UNDERVEIS_GRUNNLAG (behandling_id, perioder_id, sporing_id) SELECT ?, perioder_id, sporing_id from UNDERVEIS_GRUNNLAG where behandling_id = ? and aktiv
        """.trimIndent()

        connection.execute(query) {
            setParams {
                setLong(1, tilBehandling.toLong())
                setLong(2, fraBehandling.toLong())
            }
        }
    }
}
