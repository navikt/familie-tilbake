package no.nav.tilbakekreving.api

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import no.nav.familie.tilbake.OppslagSpringRunnerTest
import no.nav.familie.tilbake.behandling.BehandlingRepository
import no.nav.familie.tilbake.behandling.FagsakRepository
import no.nav.familie.tilbake.common.exceptionhandler.Feil
import no.nav.familie.tilbake.common.exceptionhandler.ForbiddenError
import no.nav.familie.tilbake.data.Testdata
import no.nav.familie.tilbake.dokumentbestilling.felles.BrevsporingRepository
import no.nav.familie.tilbake.dokumentbestilling.felles.domain.Brevtype
import no.nav.familie.tilbake.kravgrunnlag.KravgrunnlagRepository
import no.nav.tilbakekreving.e2e.KravgrunnlagGenerator
import no.nav.tilbakekreving.kontrakter.frontend.models.VedtaksdokumentDto
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.context.WebApplicationContext
import java.math.BigInteger
import java.util.UUID

@ActiveProfiles("ny-modell")
class VedtakDokumentGammelModellTest : OppslagSpringRunnerTest() {
    @Autowired
    private lateinit var vedtakDokumentController: VedtakDokumentController

    @Autowired
    private lateinit var brevsporingRepository: BrevsporingRepository

    @Autowired
    private lateinit var behandlingRepository: BehandlingRepository

    @Autowired
    private lateinit var fagsakRepository: FagsakRepository

    @Autowired
    private lateinit var kravgrunnlagRepository: KravgrunnlagRepository

    @Autowired
    private lateinit var webApplicationContext: WebApplicationContext

    @Test
    fun `tomt token`() {
        shouldThrow<Feil> { vedtakDokumentController.dokumentHentVedtaksdokumenter("", nyttVedtakId().toString()) }
            .httpStatus shouldBe HttpStatus.UNAUTHORIZED
    }

    @Test
    fun `HTTP-kall uten Authorization-header`() {
        val mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build()

        mockMvc.get("/api/v1/dokumenter/vedtak/{vedtakId}", nyttVedtakId().toString())
            .andExpect { status { isUnauthorized() } }
    }

    @Test
    fun `token uten påkrevd rolle`() {
        shouldThrow<ForbiddenError> { vedtakDokumentController.dokumentHentVedtaksdokumenter(UTEN_ROLLE, nyttVedtakId().toString()) }
    }

    @Test
    fun `flere brev for en behandling og brev for andre behandlinger`() {
        val vedtakId = nyttVedtakId()
        val fagsak = fagsakRepository.insert(Testdata.fagsak())
        val førsteBehandling = opprettBehandling(fagsak.id, vedtakId)
        val annenBehandling = opprettBehandling(fagsak.id, nyttVedtakId())
        val annenFagsak = fagsakRepository.insert(Testdata.fagsak())
        val behandlingPåAnnenFagsak = opprettBehandling(annenFagsak.id, nyttVedtakId())
        brevsporingRepository.insert(
            Testdata.lagBrevsporing(førsteBehandling, journalpostId = "journalpost-1", dokumentId = "dokument-1", brevtype = Brevtype.VEDTAK),
        )
        brevsporingRepository.insert(
            Testdata.lagBrevsporing(
                førsteBehandling,
                journalpostId = "journalpost-2",
                dokumentId = "dokument-2",
                brevtype = Brevtype.VEDTAK,
            ),
        )
        brevsporingRepository.insert(
            Testdata.lagBrevsporing(
                førsteBehandling,
                journalpostId = "journalpost-varsel",
                dokumentId = "dokument-varsel",
                brevtype = Brevtype.VARSEL,
            ),
        )
        brevsporingRepository.insert(
            Testdata.lagBrevsporing(
                førsteBehandling,
                journalpostId = "journalpost-henleggelse",
                dokumentId = "dokument-henleggelse",
                brevtype = Brevtype.HENLEGGELSE,
            ),
        )
        brevsporingRepository.insert(
            Testdata.lagBrevsporing(annenBehandling, journalpostId = "journalpost-3", dokumentId = "dokument-3", brevtype = Brevtype.VEDTAK),
        )
        brevsporingRepository.insert(
            Testdata.lagBrevsporing(behandlingPåAnnenFagsak, journalpostId = "journalpost-4", dokumentId = "dokument-4", brevtype = Brevtype.VEDTAK),
        )

        val response = vedtakDokumentController.dokumentHentVedtaksdokumenter(GODKJENT, vedtakId.toString())

        response.statusCode shouldBe HttpStatus.OK
        response.body.shouldNotBeNull() shouldContainExactlyInAnyOrder listOf(
            VedtaksdokumentDto(journalpostId = "journalpost-1", dokumentInfoId = "dokument-1"),
            VedtaksdokumentDto(journalpostId = "journalpost-2", dokumentInfoId = "dokument-2"),
        )
    }

    @Test
    fun `behandling uten brevsporing og brev for en annen behandling`() {
        val vedtakId = nyttVedtakId()
        val fagsak = fagsakRepository.insert(Testdata.fagsak())
        opprettBehandling(fagsak.id, vedtakId)
        val annenBehandling = opprettBehandling(fagsak.id, nyttVedtakId())
        brevsporingRepository.insert(
            Testdata.lagBrevsporing(annenBehandling, journalpostId = "journalpost-annen", dokumentId = "dokument-annen"),
        )

        val response = vedtakDokumentController.dokumentHentVedtaksdokumenter(GODKJENT, vedtakId.toString())

        response.statusCode shouldBe HttpStatus.OK
        response.body.shouldNotBeNull() shouldBe emptyList<VedtaksdokumentDto>()
    }

    private fun opprettBehandling(fagsakId: UUID, vedtakId: BigInteger): UUID {
        val behandling = behandlingRepository.insert(Testdata.lagBehandling(fagsakId))
        kravgrunnlagRepository.insert(Testdata.lagKravgrunnlag(behandling.id, vedtakId = vedtakId))
        return behandling.id
    }

    private fun nyttVedtakId(): BigInteger =
        BigInteger.valueOf(8_000_000_000_000_000_000L) + KravgrunnlagGenerator.nextId(18).toBigInteger()

    private companion object {
        const val GODKJENT = "Bearer godkjent-token"
        const val UTEN_ROLLE = "Bearer uten-rolle-token"
    }
}
