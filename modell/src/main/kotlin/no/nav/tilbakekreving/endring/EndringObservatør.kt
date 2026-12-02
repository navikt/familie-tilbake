package no.nav.tilbakekreving.endring

import no.nav.tilbakekreving.api.v2.fagsystem.ForenkletBehandlingsstatus
import no.nav.tilbakekreving.behandling.saksbehandling.Venter
import no.nav.tilbakekreving.fagsystem.Ytelse
import no.nav.tilbakekreving.kontrakter.behandling.Behandlingsstatus
import no.nav.tilbakekreving.kontrakter.behandling.Behandlingstype
import no.nav.tilbakekreving.kontrakter.beregning.Vedtaksresultat
import no.nav.tilbakekreving.kontrakter.periode.Datoperiode
import no.nav.tilbakekreving.kontrakter.tilstand.TilbakekrevingTilstand
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.util.UUID

interface EndringObservatør {
    fun behandlingsstatusOppdatert(
        behandlingId: UUID,
        forrigeBehandlingId: UUID?,
        eksternFagsystemId: String,
        eksternBehandlingId: String,
        ytelse: Ytelse,
        tilstand: TilbakekrevingTilstand,
        behandlingstatus: Behandlingsstatus,
        vedtaksresultat: Vedtaksresultat?,
        venterPåBruker: Boolean,
        ansvarligEnhet: String?,
        ansvarligSaksbehandler: String,
        ansvarligBeslutter: String?,
        totaltFeilutbetaltBeløp: BigDecimal?,
        totalFeilutbetaltPeriode: Datoperiode?,
        behandlingstype: Behandlingstype,
        behandlingsårsakstype: String?,
    )

    fun behandlingEndret(behandlingEndret: BehandlingEndret)

    fun vedtakFattet(
        behandlingId: UUID,
        forrigeBehandlingId: UUID?,
        behandlingOpprettet: OffsetDateTime,
        eksternFagsystemId: String,
        eksternBehandlingId: String,
        ytelse: Ytelse,
        vedtakFattetTidspunkt: OffsetDateTime,
        ansvarligEnhet: String?,
        ansvarligSaksbehandler: String,
        ansvarligBeslutter: String,
        vurderteUtbetalinger: List<VurdertUtbetaling>,
        behandlingstype: Behandlingstype,
    )

    class BehandlingEndret internal constructor(
        val behandlingId: UUID,
        val vedtakGjelderId: String,
        val eksternFagsakId: String,
        val ytelse: Ytelse,
        val eksternBehandlingId: String?,
        val sakOpprettet: LocalDateTime,
        val varselSendt: LocalDate?,
        val vedtaksdato: LocalDate?,
        val venter: Venter?,
        val behandlingsstatus: ForenkletBehandlingsstatus,
        val forrigeBehandlingsstatus: ForenkletBehandlingsstatus?,
        val totaltFeilutbetaltBeløp: BigDecimal,
        val hentSaksbehandlingURL: (String) -> String,
        val fullstendigPeriode: Datoperiode,
    )
}
