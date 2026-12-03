package no.nav.tilbakekreving.repository

import no.nav.tilbakekreving.entities.BrevEntity
import no.nav.tilbakekreving.entities.BrevtypeEntity
import no.nav.tilbakekreving.entities.InformasjonsbrevEntity
import no.nav.tilbakekreving.entities.VarselbrevEntity
import no.nav.tilbakekreving.entities.VedtaksbrevEntity
import no.nav.tilbakekreving.entity.BrevEntityMapper
import no.nav.tilbakekreving.entity.Entity.Companion.get
import no.nav.tilbakekreving.entity.FieldConverter
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.util.UUID
import kotlin.collections.singleOrNull

@Repository
class NyBrevRepository(
    private val jdbcTemplate: JdbcTemplate,
) {
    fun hentBrev(tilbakekrevingId: String): List<BrevEntity> {
        return jdbcTemplate.timedQuery(
            "tilbakekreving_brev",
            "SELECT * FROM tilbakekreving_brev WHERE tilbakekreving_ref = ?",
            FieldConverter.NumericId.convert(tilbakekrevingId),
        ) { resultSet, _ ->
            val id = resultSet[BrevEntityMapper.id]
            BrevEntityMapper.map(resultSet, hentVarselbrev(id), hentVedtaksbrev(id), hentInformasjonsbrev(id))
        }
    }

    fun hentVarselbrev(brevId: UUID): VarselbrevEntity? {
        return jdbcTemplate.timedQuery(
            "tilbakekreving_varselbrev",
            "SELECT * FROM tilbakekreving_varselbrev WHERE id = ?",
            brevId,
        ) { resultSet, _ ->
            BrevEntityMapper.VarselbrevEntityMapper.map(resultSet)
        }.singleOrNull()
    }

    fun hentVedtaksbrev(brevId: UUID): VedtaksbrevEntity? {
        return jdbcTemplate.timedQuery(
            "tilbakekreving_vedtaksbrev",
            "SELECT * FROM tilbakekreving_vedtaksbrev WHERE id = ?",
            brevId,
        ) { resultSet, _ ->
            BrevEntityMapper.VedtaksbrevEntityMapper.map(resultSet)
        }.singleOrNull()
    }

    fun hentInformasjonsbrev(brevId: UUID): InformasjonsbrevEntity? {
        return jdbcTemplate.timedQuery(
            "tilbakekreving_informasjonsbrev",
            "SELECT * FROM tilbakekreving_informasjonsbrev WHERE id = ?",
            brevId,
        ) { resultSet, _ ->
            BrevEntityMapper.InformasjonsbrevEntityMapper.map(resultSet)
        }.singleOrNull()
    }

    fun lagre(brevListe: List<BrevEntity>, tilbakekrevingId: String) {
        jdbcTemplate.update("DELETE FROM tilbakekreving_brev WHERE tilbakekreving_ref=?;", tilbakekrevingId)
        for (brev in brevListe) {
            BrevEntityMapper.upsertQuery(jdbcTemplate, brev)
            when (brev.brevtype) {
                BrevtypeEntity.VARSELBREV -> {
                    BrevEntityMapper.VarselbrevEntityMapper.upsertQuery(jdbcTemplate, brev.varselbrevEntity!!)
                }
                BrevtypeEntity.VEDTAKSBREV -> {
                    BrevEntityMapper.VedtaksbrevEntityMapper.upsertQuery(jdbcTemplate, brev.vedtaksbrevEntity!!)
                }
                BrevtypeEntity.INFORMASJONSBREV -> {
                    BrevEntityMapper.InformasjonsbrevEntityMapper.upsertQuery(jdbcTemplate, brev.informasjonsbrevEntity!!)
                }
                BrevtypeEntity.VARSEL_BREV -> {
                    throw IllegalArgumentException("Deprecated enum")
                }
            }
        }
    }
}
