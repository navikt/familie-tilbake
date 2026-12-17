package no.nav.tilbakekreving.entity

import no.nav.tilbakekreving.brev.Forsendelse
import no.nav.tilbakekreving.brev.Informasjonsbrevtype
import no.nav.tilbakekreving.brev.Vedtaksbrev
import no.nav.tilbakekreving.entities.BrevEntity
import no.nav.tilbakekreving.entities.BrevtypeEntity
import no.nav.tilbakekreving.entities.ForsendelseEntity
import no.nav.tilbakekreving.entities.ForsendelserEntity
import no.nav.tilbakekreving.entities.HistorikkReferanseEntity
import no.nav.tilbakekreving.entities.InformasjonsbrevEntity
import no.nav.tilbakekreving.entities.VarselbrevEntity
import no.nav.tilbakekreving.entities.VedtaksbrevEntity
import java.sql.ResultSet
import java.util.UUID

object BrevEntityMapper : Entity<BrevEntity, UUID, UUID>(
    "tilbakekreving_brev",
    BrevEntity::id,
    FieldConverter.UUIDConverter.required(),
) {
    val tilbakekrevingRef = field(
        "tilbakekreving_ref",
        { it.tilbakekrevingRef },
        FieldConverter.NumericId,
    )

    val brevType = field(
        "brevtype",
        BrevEntity::brevtype,
        FieldConverter.EnumConverter.of<BrevtypeEntity>().required(),
    )

    val opprettet = field(
        "opprettet",
        BrevEntity::opprettet,
        FieldConverter.LocalDateTimeConverter.required(),
    )

    fun map(
        resultSet: ResultSet,
        varselbrevEntity: VarselbrevEntity?,
        vedtaksbrevEntity: VedtaksbrevEntity?,
        informasjonsbrevEntity: InformasjonsbrevEntity?,
    ): BrevEntity {
        return BrevEntity(
            id = resultSet[id],
            tilbakekrevingRef = resultSet[tilbakekrevingRef],
            brevtype = resultSet[brevType],
            varselbrevEntity = varselbrevEntity,
            vedtaksbrevEntity = vedtaksbrevEntity,
            informasjonsbrevEntity = informasjonsbrevEntity,
            opprettet = resultSet[opprettet],
        )
    }

    object VarselbrevEntityMapper : Entity<VarselbrevEntity, UUID, UUID>(
        "tilbakekreving_varselbrev",
        VarselbrevEntity::id,
        FieldConverter.UUIDConverter.required(),
    ) {
        val kravgrunnlagRef = field(
            "kravgrunnlag_ref",
            { it.kravgrunnlagRef.id },
            FieldConverter.UUIDConverter.required(),
        )

        val sendtTid = field(
            "sendt_tid",
            VarselbrevEntity::sendtTid,
            FieldConverter.LocalDateConverter.required(),
        )

        val fristForUttalelse = field(
            "frist_for_uttalelse",
            VarselbrevEntity::fristForUttalelse,
            FieldConverter.LocalDateConverter,
        )

        val journalpostId = field(
            "journalpost_id",
            { it.forsendelser.hovedforsendelse.journalpostId },
            FieldConverter.StringConverter,
        )

        val dokumentInfoId = field(
            "dokument_info_id",
            { it.forsendelser.hovedforsendelse.dokumentInfoId },
            FieldConverter.StringConverter,
        )

        val ansvarligSaksbehandlerIdent = field(
            "ansvarlig_saksbehandler_ident",
            VarselbrevEntity::ansvarligSaksbehandlerIdent,
            FieldConverter.StringConverter.required(),
        )

        val tekstFraSaksbehandler = field(
            "tekst_fra_saksbehandler",
            VarselbrevEntity::tekstFraSaksbehandler,
            FieldConverter.StringConverter.required(),
        )

        fun map(resultSet: ResultSet): VarselbrevEntity {
            return VarselbrevEntity(
                id = resultSet[id],
                kravgrunnlagRef = HistorikkReferanseEntity(resultSet[kravgrunnlagRef]),
                forsendelser = ForsendelserEntity(
                    hovedforsendelse = ForsendelseEntity(
                        id = Forsendelse.TilBruker.MIDLERTIDIG_FORSENDELSE_ID,
                        mottakertype = ForsendelseEntity.Mottakertype.BRUKER,
                        distribuert = false,
                        journalpostId = resultSet[journalpostId],
                        dokumentInfoId = resultSet[VedtaksbrevEntityMapper.dokumentInfoId],
                    ),
                    tilleggsforsendelse = null,
                ),
                sendtTid = resultSet[sendtTid],
                ansvarligSaksbehandlerIdent = resultSet[ansvarligSaksbehandlerIdent],
                fristForUttalelse = resultSet[fristForUttalelse],
                tekstFraSaksbehandler = resultSet[tekstFraSaksbehandler],
            )
        }
    }

    object VedtaksbrevEntityMapper : Entity<VedtaksbrevEntity, UUID, UUID>(
        "tilbakekreving_vedtaksbrev",
        VedtaksbrevEntity::id,
        FieldConverter.UUIDConverter.required(),
    ) {
        val sendtTid = field(
            "sendt_tid",
            VedtaksbrevEntity::sendtTid,
            FieldConverter.LocalDateConverter,
        )

        val journalpostId = field(
            "journalpost_id",
            { it.forsendelser.hovedforsendelse.journalpostId },
            FieldConverter.StringConverter,
        )

        val dokumentInfoId = field(
            "dokument_info_id",
            { it.forsendelser.hovedforsendelse.dokumentInfoId },
            FieldConverter.StringConverter,
        )

        val vedtaksbrevtype = field(
            "vedtaksbrevtype",
            VedtaksbrevEntity::vedtaksbrevtype,
            FieldConverter.EnumConverter.of<Vedtaksbrev.Vedtaksbrevtype>().required(),
        )

        fun map(resultSet: ResultSet): VedtaksbrevEntity {
            return VedtaksbrevEntity(
                id = resultSet[id],
                forsendelser = ForsendelserEntity(
                    hovedforsendelse = ForsendelseEntity(
                        id = Forsendelse.TilBruker.MIDLERTIDIG_FORSENDELSE_ID,
                        mottakertype = ForsendelseEntity.Mottakertype.BRUKER,
                        distribuert = false,
                        journalpostId = resultSet[journalpostId],
                        dokumentInfoId = resultSet[dokumentInfoId],
                    ),
                    tilleggsforsendelse = null,
                ),
                sendtTid = resultSet[sendtTid]!!,
                vedtaksbrevtype = resultSet[vedtaksbrevtype],
            )
        }
    }

    object InformasjonsbrevEntityMapper : Entity<InformasjonsbrevEntity, UUID, UUID>(
        "tilbakekreving_informasjonsbrev",
        InformasjonsbrevEntity::id,
        FieldConverter.UUIDConverter.required(),
    ) {
        val type = field(
            "informasjonsbrevtype",
            InformasjonsbrevEntity::type,
            FieldConverter.EnumConverter.of<Informasjonsbrevtype>().required(),
        )

        val sendtTid = field(
            "sendt_tid",
            InformasjonsbrevEntity::sendtTid,
            FieldConverter.LocalDateConverter.required(),
        )

        val journalpostId = field(
            "journalpost_id",
            { it.forsendelser.hovedforsendelse.journalpostId },
            FieldConverter.StringConverter,
        )

        val dokumentInfoId = field(
            "dokument_info_id",
            { it.forsendelser.hovedforsendelse.dokumentInfoId },
            FieldConverter.StringConverter,
        )

        fun map(resultSet: ResultSet): InformasjonsbrevEntity {
            return InformasjonsbrevEntity(
                id = resultSet[id],
                type = resultSet[type],
                forsendelser = ForsendelserEntity(
                    hovedforsendelse = ForsendelseEntity(
                        id = Forsendelse.TilBruker.MIDLERTIDIG_FORSENDELSE_ID,
                        mottakertype = ForsendelseEntity.Mottakertype.BRUKER,
                        distribuert = false,
                        journalpostId = resultSet[journalpostId],
                        dokumentInfoId = resultSet[dokumentInfoId],
                    ),
                    tilleggsforsendelse = null,
                ),
                sendtTid = resultSet[sendtTid],
            )
        }
    }
}
