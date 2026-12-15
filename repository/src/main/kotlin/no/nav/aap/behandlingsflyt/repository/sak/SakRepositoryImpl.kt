package no.nav.aap.behandlingsflyt.repository.sak

import io.opentelemetry.instrumentation.annotations.WithSpan
import no.nav.aap.behandlingsflyt.kontrakt.behandling.TypeBehandling
import no.nav.aap.behandlingsflyt.kontrakt.sak.Saksnummer
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.Person
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.PersonId
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.Sak
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.SakId
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.SakRepository
import no.nav.aap.behandlingsflyt.utils.FarligMutering
import no.nav.aap.komponenter.dbconnect.DBConnection
import no.nav.aap.komponenter.dbconnect.Row
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Tid
import no.nav.aap.lookup.repository.Factory
import org.slf4j.LoggerFactory
import java.time.LocalDate

class SakRepositoryImpl(private val connection: DBConnection) : SakRepository {
    private val log = LoggerFactory.getLogger(javaClass)

    companion object : Factory<SakRepositoryImpl> {
        override fun konstruer(connection: DBConnection): SakRepositoryImpl {
            return SakRepositoryImpl(connection)
        }
    }

    private val personRepository = PersonRepositoryImpl(connection)

    @WithSpan
    override fun finnEllerOpprett(person: Person, søknadsdato: LocalDate): Sak {
        val relevantesaker = finnRelevanteSaker(person.id)

        if (relevantesaker.isEmpty()) {
            return opprett(person, søknadsdato)
        }

        return relevantesaker
            .firstOrNull { it.rettighetsperiode.inneholder(søknadsdato) }
            ?: relevantesaker.first()
    }

    @WithSpan
    private fun opprett(person: Person, søknadsdato: LocalDate): Sak {
        val sakId = connection.queryFirst("SELECT nextval('SEQ_SAKSNUMMER') as nextval") {
            setRowMapper { row ->
                row.getLong("nextval")
            }
        }
        val saksnummer = Saksnummer.valueOf(sakId)
        val periode = Periode(søknadsdato, Tid.MAKS)
        val keys = connection.executeReturnKey(
            """INSERT INTO SAK (saksnummer, person_id, rettighetsperiode) VALUES (?, ?, ?::daterange)"""
        ) {
            setParams {
                setString(1, saksnummer.toString())
                setLong(2, person.id.id)
                setPeriode(3, periode)
            }
        }
        log.info("Opprettet sak med ID: $keys. Saksnummer: $saksnummer")
        return Sak(SakId(keys), saksnummer, person, periode)
    }

    override fun finnAlleSakIder(): List<SakId> {
        return connection.queryList("SELECT id FROM SAK") {
            setRowMapper { row -> SakId(row.getLong("id")) }
        }
    }

    fun backfillSakstatusDatadelingHentSakIderMellom(fra: Long, til: Long): List<SakId> {
        return connection.queryList("SELECT id FROM SAK WHERE id BETWEEN ? AND ?") {
            setParams {
                setLong(1, fra)
                setLong(2, til)
            }
            setRowMapper { row -> SakId(row.getLong("id")) }
        }
    }

    override fun finnSiste(antall: Int): List<Sak> {
        return connection.queryList("SELECT * FROM SAK ORDER BY id DESC LIMIT ?") {
            setParams {
                setInt(1, antall)
            }
            setRowMapper { row -> mapSak(row) }
        }
    }

    override fun finnSakerFor(personId: PersonId): List<Sak> {
        return connection.queryList(
            """SELECT * FROM SAK WHERE person_id = ?"""
        ) {
            setParams {
                setLong(1, personId.id)
            }
            setRowMapper { row ->
                mapSak(row)
            }
        }
    }

    private fun finnRelevanteSaker(personId: PersonId): List<Sak> {
        return connection.queryList(
            """
            select * from sak
            where person_id = ? 
            and not exists(
                select true 
                from behandling
                join trukket_soknad_grunnlag on behandling.id = trukket_soknad_grunnlag.behandling_id
                join trukket_soknad_vurderinger on trukket_soknad_grunnlag.vurderinger_id = trukket_soknad_vurderinger.id
                join trukket_soknad_vurdering on trukket_soknad_vurderinger.id = trukket_soknad_vurdering.vurderinger_id
                where trukket_soknad_grunnlag.aktiv
                and trukket_soknad_vurdering.skal_trekkes
                and sak.id = behandling.sak_id
            )
        """.trimIndent()
        ) {
            setParams {
                setLong(1, personId.id)
            }
            setRowMapper { row ->
                mapSak(row)
            }
        }
    }

    override fun hent(sakId: SakId): Sak {
        return connection.queryFirst(
            """SELECT * FROM SAK WHERE id = ?"""
        ) {
            setParams {
                setLong(1, sakId.toLong())
            }
            setRowMapper { row ->
                mapSak(row)
            }
        }
    }

    override fun hentSaksnummer(sakId: SakId): Saksnummer {
        return connection.queryFirst(
            "SELECT saksnummer FROM SAK WHERE id = ?"
        ) {
            setParams {
                setLong(1, sakId.toLong())
            }
            setRowMapper { row ->
                Saksnummer(row.getString("saksnummer"))
            }
        }
    }

    override fun hent(saksnummer: Saksnummer): Sak {
        return connection.queryFirst("SELECT * FROM SAK WHERE saksnummer = ?") {
            setParams {
                setString(1, saksnummer.toString())
            }
            setRowMapper { row ->
                mapSak(row)
            }
        }
    }

    override fun hentHvisFinnes(saksnummer: Saksnummer): Sak? {
        return connection.queryFirstOrNull("SELECT * FROM SAK WHERE saksnummer = ?") {
            setParams {
                setString(1, saksnummer.toString())
            }
            setRowMapper { row ->
                mapSak(row)
            }
        }
    }

    override fun finnPersonId(sakId: SakId): PersonId {
        return connection.queryFirst(
            """SELECT person_id FROM SAK WHERE id = ?"""
        ) {
            setParams {
                setLong(1, sakId.toLong())
            }
            setRowMapper { row ->
                row.getLong("person_id").let(::PersonId)
            }
        }
    }

    override fun slett(behandlingId: BehandlingId) {
        // Sak skal ikke slettes ved trekking av søknad
    }

    private fun mapSak(row: Row) = Sak(
        id = SakId(row.getLong("id")),
        person = personRepository.hent(row.getLong("person_id").let(::PersonId)),
        rettighetsperiode = row.getPeriode("rettighetsperiode"),
        saksnummer = Saksnummer(row.getString("saksnummer")),
        opprettetTidspunkt = row.getLocalDateTime("opprettet_tid")
    )

    @FarligMutering
    @WithSpan
    override fun oppdaterRettighetsperiode(sak: Sak, periode: Periode) {
        val query = """
            UPDATE SAK SET rettighetsperiode = ?::daterange WHERE id = ?
        """.trimIndent()

        connection.execute(query) {
            setParams {
                setPeriode(1, periode)
                setLong(2, sak.id.toLong())
            }
        }
    }

    override fun finnSakerMedFritakMeldeplikt(): List<SakId> {
        val sql = """
            select distinct gvb.sak_id as sak_id
            from gjeldende_vedtatte_behandlinger gvb
                join meldeplikt_fritak_grunnlag g on gvb.behandling_id = g.behandling_id
                join meldeplikt_fritak_vurdering v on g.meldeplikt_id = v.meldeplikt_id
            where g.aktiv = true and v.har_fritak = true;
        """.trimIndent()

        return connection.queryList(sql) {
            setRowMapper {
                SakId(it.getLong("sak_id"))
            }
        }
    }

    override fun finnSakerMedInstitusjonsOpphold(): List<Sak> {
        val sql = """
       select distinct
    s.id,
    s.person_id,
    s.rettighetsperiode,
    s.saksnummer,
    s.status,
    s.opprettet_tid
from sak s
         join behandling b on b.sak_id = s.id
where not exists (
    select 1
    from behandling b_forrige
    where b_forrige.forrige_id = b.id
)
  and exists (
    select 1
    from opphold_grunnlag g
    where g.behandling_id = b.id
      and g.aktiv = true
      and (
        g.helseopphold_vurderinger_id is null
            or exists (
            select 1
            from helseopphold_vurderinger v
            where v.id = g.helseopphold_vurderinger_id
        )
        )
)
  and exists (
    select 1
    from opphold o
             join opphold_grunnlag g2 on g2.opphold_person_id = o.opphold_person_id
    where g2.behandling_id = b.id
)
        """.trimIndent()

        return connection.queryList(sql) {
            setRowMapper { row -> mapSak(row) }
        }
    }

    override fun finnSakerMedAvsluttedeBehandlingerUtenRiktigSluttdatoPåRettighetsperiode(): List<Sak> {
        val sql = """
            select * from sak s
                where s.id not in (select sak_id from behandling where status not in ('AVSLUTTET', 'IVERKSETTES') and type = ANY(?::text[]))
            AND upper(s.rettighetsperiode) < ? AND upper(rettighetsperiode)-lower(rettighetsperiode) > 1;
        """.trimIndent()

        return connection.queryList(sql) {
            setParams {
                setArray(1, listOf(TypeBehandling.Førstegangsbehandling, TypeBehandling.Revurdering).map { it.identifikator() })
                setLocalDate(2, Tid.MAKS)
            }
            setRowMapper { row -> mapSak(row) }
        }
    }

    /**
     * Henter saker hvor barnetillegg er relevant fra og med gitt dato
     *
     * Barnetillegg og rett til AAP må gjelde samtidig og overlappet må vare til påDato eller senere
     */
    override fun finnSakerMedBarnetillegg(påDato: LocalDate): List<SakId> {
        /* `x * y` er snittet av to daterange.
           Postgres lagrer daterange som [fom, tom + 1): nedre grense er inklusiv, men upper() er EKSKLUSIV,
           altså første dag etter siste gyldige dag. En periode som slutter 31.12.2026 har upper() = 1.1.2027.
           Derfor er `upper(...) > påDato` (strengt større enn, ikke >=) riktig:
           siste gyldige dag >= påDato  <=>  upper() - 1 >= påDato  <=>  upper() > påDato
           Med >= ville en periode som slutter dagen før påDato blitt med feilaktig.
           Betyr at begge gjelder samtidig på påDato eller senere. */
        val sql = """
            select distinct gvb.sak_id as id
            from tilkjent_ytelse ty
                -- gjeldende_vedtatte_behandliger er database-view definert i flyway
                join gjeldende_vedtatte_behandlinger gvb on ty.behandling_id = gvb.behandling_id
                join tilkjent_periode tp on ty.id = tp.tilkjent_ytelse_id
                join rettighetstype_grunnlag rg on rg.behandling_id = gvb.behandling_id and rg.aktiv = true
                join rettighetstype_periode rp on rp.perioder_id = rg.perioder_id
            where ty.aktiv = true
                and tp.barnetillegg > 0
                and tp.periode && rp.periode
                and upper(tp.periode * rp.periode) > ?::date;
        """.trimIndent()

        return connection.queryList(sql) {
            setParams {
                setLocalDate(1, påDato)
            }
            setRowMapper {
                SakId(it.getLong("id"))
            }
        }
    }

    override fun kopier(fraBehandling: BehandlingId, tilBehandling: BehandlingId) {
        // Denne trengs ikke implementeres
    }

    fun hentSakHvisEksisterer(sakId: Long): Sak? {
        return connection.queryFirstOrNull("SELECT * FROM SAK WHERE id = ?") {
            setParams {
                setLong(1, sakId)
            }
            setRowMapper { row ->
                mapSak(row)
            }
        }
    }
}
