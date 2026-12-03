package no.nav.tilbakekreving.entities

import no.nav.tilbakekreving.brev.Brev
import no.nav.tilbakekreving.kravgrunnlag.KravgrunnlagHistorikk
import java.time.LocalDateTime
import java.util.UUID

data class BrevEntity(
    override val id: UUID,
    val tilbakekrevingRef: String,
    val brevtype: BrevtypeEntity,
    val varselbrevEntity: VarselbrevEntity?,
    val vedtaksbrevEntity: VedtaksbrevEntity?,
    val informasjonsbrevEntity: InformasjonsbrevEntity?,
    override val opprettet: LocalDateTime,
) : HistorikkInnslagEntity<UUID> {
    fun fraEntity(kravgrunnlagHistorikk: KravgrunnlagHistorikk): Brev {
        return when (brevtype) {
            BrevtypeEntity.VARSELBREV, BrevtypeEntity.VARSEL_BREV -> {
                varselbrevEntity!!.fraEntity(
                    id,
                    kravgrunnlagHistorikk,
                    opprettet,
                )
            }
            BrevtypeEntity.VEDTAKSBREV -> {
                vedtaksbrevEntity!!.fraEntity(id, opprettet)
            }
            BrevtypeEntity.INFORMASJONSBREV -> {
                informasjonsbrevEntity!!.fraEntity(id, opprettet)
            }
        }
    }
}

enum class BrevtypeEntity {
    @Deprecated("midreltidig, fjernes etter prodsatt og migrering")
    VARSEL_BREV,
    VARSELBREV,
    VEDTAKSBREV,
    INFORMASJONSBREV,
}
