package no.nav.tilbakekreving.behandling.saksbehandling

import no.nav.tilbakekreving.Klokke
import no.nav.tilbakekreving.breeeev.mottaker.BrevmottakereForDistribusjon
import no.nav.tilbakekreving.eksternfagsak.EksternFagsakRevurdering
import no.nav.tilbakekreving.entities.ForeslåVedtakStegEntity
import no.nav.tilbakekreving.feil.ModellFeil
import no.nav.tilbakekreving.feil.Sporing
import no.nav.tilbakekreving.hendelse.KravgrunnlagHendelse
import no.nav.tilbakekreving.kontrakter.behandlingskontroll.Behandlingssteg
import no.nav.tilbakekreving.kravgrunnlag.KravgrunnlagSammenligning
import java.util.UUID

class ForeslåVedtakSteg(
    private val id: UUID,
    private var vurdert: Boolean,
    private var brevmottakere: BrevmottakereForDistribusjon?,
    private var tilbakeført: ÅrsakTilTilbakeføring?,
) : Saksbehandlingsteg {
    override val type = Behandlingssteg.FORESLÅ_VEDTAK

    fun klon(): ForeslåVedtakSteg {
        return ForeslåVedtakSteg(
            id = UUID.randomUUID(),
            vurdert = false,
            brevmottakere = null,
            tilbakeført = ÅrsakTilTilbakeføring.Revurdering,
        )
    }

    override fun erFullstendig(klokke: Klokke): Boolean = vurdert

    override fun erPåbegynt(): Boolean = vurdert

    override fun trengerNyVurdering(): ÅrsakTilTilbakeføring? {
        return tilbakeført
    }

    override fun underkjennSteget() {
        vurdert = false
        tilbakeført = ÅrsakTilTilbakeføring.Underkjent
    }

    internal fun håndter(brevmottakere: BrevmottakereForDistribusjon) {
        this.vurdert = true
        this.tilbakeført = null
        this.brevmottakere = brevmottakere
    }

    internal fun brevmottakereForDistribusjon(sporing: Sporing): BrevmottakereForDistribusjon = brevmottakere ?: throw ModellFeil.UgyldigOperasjonException("Kan ikke sende vedtaksbrev. Brevmottakere er ikke valgt", sporing)

    fun tilEntity(behandlingRef: UUID): ForeslåVedtakStegEntity {
        return ForeslåVedtakStegEntity(
            id = id,
            behandlingRef = behandlingRef,
            vurdert = vurdert,
            sendVedtaksbrevTilMottaker = this.brevmottakere?.sendesTilMottaker,
            sendVedtaksbrevTilTilleggsmottaker = this.brevmottakere?.sendesTilTilleggsmottaker,
            tilbakeført = tilbakeført,
        )
    }

    override fun periodeEndret(forskjell: KravgrunnlagSammenligning.Forskjell.EndretPeriode) {
        tilbakeført = ÅrsakTilTilbakeføring.NyttKravgrunnlag
    }

    override fun periodeFjernet(periode: KravgrunnlagSammenligning.Forskjell.FjernetPeriode) {
        tilbakeført = ÅrsakTilTilbakeføring.NyttKravgrunnlag
    }

    override fun nullstill(
        kravgrunnlag: KravgrunnlagHendelse,
        eksternFagsakRevurdering: EksternFagsakRevurdering,
    ) {
        vurdert = false
    }

    companion object {
        fun opprett() = ForeslåVedtakSteg(
            id = UUID.randomUUID(),
            vurdert = false,
            brevmottakere = null,
            tilbakeført = null,
        )
    }
}
