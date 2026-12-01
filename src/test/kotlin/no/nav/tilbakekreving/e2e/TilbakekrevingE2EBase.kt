package no.nav.tilbakekreving.e2e
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import no.nav.familie.tilbake.api.BehandlingController
import no.nav.familie.tilbake.api.VilkårsvurderingController
import no.nav.familie.tilbake.config.PdlClientMock
import no.nav.familie.tilbake.kontrakter.Ressurs
import no.nav.familie.tilbake.kravgrunnlag.KravgrunnlagUtil
import no.nav.tilbakekreving.SystemKlokke
import no.nav.tilbakekreving.Tilbakekreving
import no.nav.tilbakekreving.TilbakekrevingService
import no.nav.tilbakekreving.api.BehandlingApiController
import no.nav.tilbakekreving.api.v1.dto.BehandlingsstegDto
import no.nav.tilbakekreving.api.v1.dto.BehandlingsstegVilkårsvurderingDto
import no.nav.tilbakekreving.api.v1.dto.VilkårsvurderingsperiodeDto
import no.nav.tilbakekreving.behandling.BegrunnelseForUnntak
import no.nav.tilbakekreving.behandling.Behandling
import no.nav.tilbakekreving.behandling.UttalelseInfo
import no.nav.tilbakekreving.behandling.UttalelseVurdering
import no.nav.tilbakekreving.fagsystem.FagsystemIntegrasjonService
import no.nav.tilbakekreving.kontrakter.frontend.models.FaktaPeriodeDto
import no.nav.tilbakekreving.kontrakter.periode.Datoperiode
import no.nav.tilbakekreving.kontrakter.ytelse.FagsystemDTO
import no.nav.tilbakekreving.kravgrunnlag.KravgrunnlagBufferRepository
import no.nav.tilbakekreving.kravgrunnlag.KravgrunnlagMediator
import no.nav.tilbakekreving.kravgrunnlag.StatusmeldingBufferRepository
import no.nav.tilbakekreving.repository.NyBehandlingRepository
import no.nav.tilbakekreving.repository.TilbakekrevingFilter
import no.nav.tilbakekreving.test.FellesTestdata
import no.nav.tilbakekreving.test.FellesTestdata.ANSVARLIG_SAKSBEHANDLER
import no.nav.tilbakekreving.test.FellesTestdata.SAKSBEHANDLER_IDENT
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.query
import org.springframework.test.context.ActiveProfiles
import java.time.LocalDate
import java.util.UUID
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

@ActiveProfiles("ny-modell")
open class TilbakekrevingE2EBase : E2EBase() {
    @Autowired
    private lateinit var statusmeldingBufferRepository: StatusmeldingBufferRepository

    @Autowired
    protected lateinit var behandlingRepository: NyBehandlingRepository

    @Autowired
    protected lateinit var kravgrunnlagBufferRepository: KravgrunnlagBufferRepository

    @Autowired
    protected lateinit var kravgrunnlagMediator: KravgrunnlagMediator

    @Autowired
    protected lateinit var tilbakekrevingService: TilbakekrevingService

    @Autowired
    lateinit var fagsystemIntegrasjonService: FagsystemIntegrasjonService

    @Autowired
    protected lateinit var pdlClient: PdlClientMock

    @Autowired
    protected lateinit var behandlingController: BehandlingController

    @Autowired
    protected lateinit var jdbcTemplate: JdbcTemplate

    @Autowired
    protected lateinit var behandlingApiController: BehandlingApiController

    @Autowired
    protected lateinit var vilkårsvurderingController: VilkårsvurderingController

    private val readLock = ReentrantLock()

    protected fun sendKravgrunnlag(kravgrunnlag: String) {
        val dto = KravgrunnlagUtil.unmarshalKravgrunnlag(kravgrunnlag)
        kravgrunnlagBufferRepository.lagre(
            KravgrunnlagBufferRepository.Entity(
                kravgrunnlag = kravgrunnlag,
                kravgrunnlagId = dto.kravgrunnlagId.toString(),
                fagsystemId = dto.fagsystemId,
                mottatt = SystemKlokke.nå(),
            ),
        )
    }

    fun sendKravgrunnlagOgAvventLesing(kravgrunnlag: String, forventetAntallUleste: Int = 0) {
        val dto = KravgrunnlagUtil.unmarshalKravgrunnlag(kravgrunnlag)
        sendKravgrunnlag(kravgrunnlag)
        readLock.withLock {
            kravgrunnlagMediator.lesKravgrunnlag()
        }

        tellUlesteKravgrunnlag(dto.kravgrunnlagId.toString()) shouldBe forventetAntallUleste
    }

    fun sendStatusmelding(
        statusmelding: String,
        forventetAntallUleste: Int = 0,
    ) {
        val dto = KravgrunnlagUtil.unmarshalStatusmelding(statusmelding)
        statusmeldingBufferRepository.lagre(
            StatusmeldingBufferRepository.Entity(
                id = UUID.randomUUID(),
                statusmelding = statusmelding,
                fagsystemId = dto.fagsystemId,
                vedtakId = dto.vedtakId.toString(),
                status = dto.kodeStatusKrav,
            ),
        )
        readLock.withLock {
            kravgrunnlagMediator.lesStatusmelding()
        }
        tellUlesteStatusmeldinger(dto.fagsystemId) shouldBe forventetAntallUleste
    }

    private fun tellUlesteStatusmeldinger(fagsystemId: String): Int {
        return jdbcTemplate.query("SELECT count(1) AS antall FROM statusmelding_buffer WHERE lest=false AND fagsystem_id=?;", fagsystemId) { rs, _ ->
            rs.getInt("antall")
        }.single()
    }

    fun behandlingIdFor(
        fagsystem: FagsystemDTO,
        fagsystemId: String,
    ): UUID? {
        return tilbakekreving(fagsystem, fagsystemId)?.nåværendeBehandlingId()
    }

    fun lagreUttalelse(
        behandlingId: UUID,
        uttalelse: String? = "",
    ) {
        val tilbakekrevingId = tilbakekreving(behandlingId).id
        tilbakekrevingService.hentOgLagreTilbakekreving(TilbakekrevingFilter.tilbakekreving(tilbakekrevingId)) { tilbakekreving, context ->
            tilbakekreving.gjørSaksbehandling(behandlingId, context(ANSVARLIG_SAKSBEHANDLER)) {
                lagreForhåndsvarselUnntak(BegrunnelseForUnntak.ÅPENBART_UNØDVENDIG, "Forhåndsvarsel er ikke nødvendig i testen")
                if (uttalelse == null) {
                    lagreUttalelse(UttalelseVurdering.NEI, null, "")
                } else {
                    lagreUttalelse(
                        UttalelseVurdering.JA,
                        UttalelseInfo(UUID.randomUUID(), LocalDate.now(), "Reddit", uttalelse),
                        null,
                    )
                }
            }
        }
    }

    fun tilbakekreving(behandlingId: UUID): Tilbakekreving =
        tilbakekrevingService.hentTilbakekreving(TilbakekrevingFilter.behandling(behandlingId)).shouldNotBeNull()

    fun tilbakekreving(fagsystem: FagsystemDTO, fagsystemId: String): Tilbakekreving? =
        tilbakekrevingService.hentTilbakekreving(TilbakekrevingFilter.fagsak(fagsystemId, fagsystem))

    fun behandling(behandlingId: UUID): Behandling {
        return tilbakekreving(behandlingId).hentBehandling(behandlingId)
    }

    fun allePeriodeIder(behandlingId: UUID): List<UUID> = tilbakekreving(behandlingId)
        .shouldNotBeNull()
        .tilFeilutbetalingFrontendDto(behandlingId, SystemKlokke)
        .perioder
        .map(FaktaPeriodeDto::id)

    fun <T> somSaksbehandler(
        ident: String,
        callback: () -> T,
    ): T = ContextServiceHelpers.somSaksbehandler(ident, block = callback)

    fun utførSteg(
        behandlingId: UUID,
        stegData: BehandlingsstegDto,
        ident: String = SAKSBEHANDLER_IDENT,
    ) {
        somSaksbehandler(ident) {
            behandlingController.utførBehandlingssteg(behandlingId, stegData).status shouldBe Ressurs.Status.SUKSESS
        }
    }

    fun håndterVilkårsvurdering(
        ident: String,
        behandlingId: UUID,
        vararg vurderinger: VilkårsvurderingsperiodeDto,
    ) {
        utførSteg(behandlingId, BehandlingsstegVilkårsvurderingDto(vurderinger.toList()), ident)
    }

    fun tilbakekrevVedtak(
        behandlingId: UUID,
        perioder: List<Datoperiode>,
    ) {
        somSaksbehandler(SAKSBEHANDLER_IDENT) {
            behandlingApiController.behandlingOppdaterFakta(
                behandlingId.toString(),
                BehandlingsstegGenerator.lagFaktastegVurderingFritekst(allePeriodeIder(behandlingId)),
            )
        }

        utførSteg(
            behandlingId,
            BehandlingsstegGenerator.lagIkkeForeldetVurdering(
                *perioder.toTypedArray(),
            ),
        )
        utførSteg(
            behandlingId,
            BehandlingsstegGenerator.lagVilkårsvurderingFullTilbakekreving(*perioder.toTypedArray()),
        )
        somSaksbehandler(SAKSBEHANDLER_IDENT) {
            behandlingApiController.behandlingForeslaaVedtak(behandlingId, BehandlingsstegGenerator.lagForeslåVedtakVurdering())
        }
        utførSteg(
            ident = FellesTestdata.BESLUTTER_IDENT,
            behandlingId = behandlingId,
            stegData = BehandlingsstegGenerator.lagGodkjennVedtakVurdering(),
        )
    }

    private fun tellUlesteKravgrunnlag(kravgrunnlagId: String): Int {
        return jdbcTemplate.query("SELECT count(1) AS antall FROM kravgrunnlag_buffer WHERE lest=false AND kravgrunnlag_id=?;", kravgrunnlagId) { rs, _ ->
            rs.getInt("antall")
        }.single()
    }

    companion object {
        fun Tilbakekreving.nåværendeBehandlingId() = hentBehandlingsinformasjon().behandlingId
    }
}
