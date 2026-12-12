package no.nav.tilbakekreving.brev.varselbrev

import com.fasterxml.jackson.module.kotlin.readValue
import no.nav.familie.tilbake.kontrakter.objectMapper
import no.nav.tilbakekreving.Klokke
import no.nav.tilbakekreving.brev.entities.HovedavsnittEntity
import no.nav.tilbakekreving.brev.entities.UnderavsnittEntity
import no.nav.tilbakekreving.entity.FieldConverter
import no.nav.tilbakekreving.repository.timedQuery
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.time.LocalDateTime
import java.util.UUID

@Repository
class VarselbrevDataRepository(
    private val jdbcTemplate: JdbcTemplate,
) {
    fun oppdaterVarselbrevData(behandlingId: UUID, data: VarselbrevEntity, klokke: Klokke): Pair<LocalDateTime, VarselbrevEntity> {
        val json = objectMapper.writeValueAsString(data)
        jdbcTemplate.update("INSERT INTO tilbakekreving_behandling_varselbrev(behandling_ref, data, sist_oppdatert) VALUES(?, ?::json, ?) ON CONFLICT(behandling_ref) DO UPDATE SET data=EXCLUDED.data, sist_oppdatert=EXCLUDED.sist_oppdatert;", behandlingId, json, klokke.nå())

        return hentVarselbrevData(behandlingId)!!
    }

    fun hentVarselbrevData(behandlingId: UUID): Pair<LocalDateTime, VarselbrevEntity>? {
        return jdbcTemplate.timedQuery(
            "tilbakekreving_behandling_varselbrev",
            "SELECT * FROM tilbakekreving_behandling_varselbrev WHERE behandling_ref=?;",
            behandlingId,
        ) { rs, _ ->
            FieldConverter.LocalDateTimeConverter.required().convert(rs, "sist_oppdatert") to objectMapper.readValue<VarselbrevEntity>(rs.getString("data"))
        }.singleOrNull()
    }

    data class VarselbrevEntity(
        val hovedavsnitt: HovedavsnittEntity,
        val avsnitt: List<UnderavsnittEntity>,
    )
}
