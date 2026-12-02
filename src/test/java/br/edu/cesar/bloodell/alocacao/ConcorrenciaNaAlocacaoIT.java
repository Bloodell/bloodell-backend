package br.edu.cesar.bloodell.alocacao;

import static org.assertj.core.api.Assertions.assertThat;

import br.edu.cesar.bloodell.alocacao.negocio.aplicacao.AlocacaoService;
import br.edu.cesar.bloodell.compartilhado.dominio.TipoComponente;
import br.edu.cesar.bloodell.doacaoebolsa.negocio.aplicacao.DoacaoService;
import br.edu.cesar.bloodell.doacaoebolsa.apresentacao.DoacaoDtos.DoacaoRequisicao;
import br.edu.cesar.bloodell.requisicao.negocio.aplicacao.RequisicaoService;
import br.edu.cesar.bloodell.requisicao.apresentacao.RequisicaoDtos.ItemRequisicaoEntrada;
import br.edu.cesar.bloodell.requisicao.apresentacao.RequisicaoDtos.RequisicaoEntrada;
import br.edu.cesar.bloodell.requisicao.negocio.dominio.Prioridade;
import br.edu.cesar.bloodell.suporte.TesteDeIntegracao;
import br.edu.cesar.bloodell.suporte.negocio.aplicacao.UnidadeService;
import br.edu.cesar.bloodell.suporte.apresentacao.UnidadeDtos.UnidadeRequisicao;
import br.edu.cesar.bloodell.suporte.apresentacao.UnidadeDtos.UnidadeResposta;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

class ConcorrenciaNaAlocacaoIT extends TesteDeIntegracao {

    @Autowired
    private UnidadeService unidadeService;

    @Autowired
    private DoacaoService doacaoService;

    @Autowired
    private RequisicaoService requisicaoService;

    @Autowired
    private AlocacaoService alocacaoService;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void prepararBanco(@Autowired JdbcTemplate jdbc) {
        limparBanco(jdbc);
    }

    @Test
    @DisplayName("duas alocacoes simultaneas da mesma bolsa: uma vence, a outra falha")
    void apenasUmaAlocacaoVence() throws Exception {
        UnidadeResposta hemocentro = unidadeService.cadastrarHemocentro(new UnidadeRequisicao(
                "Hemocentro Concorrencia " + System.nanoTime(), "Rua", "1", "Centro",
                "Recife", "PE", "50000-000", -8.05, -34.88));
        UnidadeResposta hospital = unidadeService.cadastrarHospital(new UnidadeRequisicao(
                "Hospital Concorrencia " + System.nanoTime(), "Rua", "2", "Centro",
                "Recife", "PE", "50000-000", -8.06, -34.89));

        doacaoService.registrar(new DoacaoRequisicao(hemocentro.id(), "AB-", 450, null,
                List.of(TipoComponente.CONCENTRADO_HEMACIAS)));

        Long primeira = requisicaoService.criar(new RequisicaoEntrada(hospital.id(), Prioridade.URGENTE,
                List.of(new ItemRequisicaoEntrada(TipoComponente.CONCENTRADO_HEMACIAS, "AB-", 1)))).id();
        Long segunda = requisicaoService.criar(new RequisicaoEntrada(hospital.id(), Prioridade.URGENTE,
                List.of(new ItemRequisicaoEntrada(TipoComponente.CONCENTRADO_HEMACIAS, "AB-", 1)))).id();

        AtomicInteger sucessos = new AtomicInteger();
        AtomicInteger falhas = new AtomicInteger();
        CountDownLatch largada = new CountDownLatch(1);
        CountDownLatch chegada = new CountDownLatch(2);

        ExecutorService executor = Executors.newFixedThreadPool(2);
        for (Long id : List.of(primeira, segunda)) {
            executor.submit(() -> {
                try {
                    largada.await();
                    alocacaoService.processar(id);
                    sucessos.incrementAndGet();
                } catch (InterruptedException interrupcao) {
                    Thread.currentThread().interrupt();
                } catch (RuntimeException esperado) {
                    falhas.incrementAndGet();
                } finally {
                    chegada.countDown();
                }
            });
        }

        largada.countDown();
        assertThat(chegada.await(30, TimeUnit.SECONDS)).isTrue();
        executor.shutdown();

        assertThat(sucessos.get())
                .as("a mesma bolsa nao pode ser alocada duas vezes")
                .isEqualTo(1);
        assertThat(falhas.get())
                .as("a segunda tentativa precisa falhar de forma controlada")
                .isEqualTo(1);

        // A contagem de threads so mostra o comportamento da chamada. Estas consultas
        // verificam o efeito comprometido no banco, que e a evidencia contra duplicacao.
        assertThat(jdbc.queryForObject("SELECT status FROM bolsas", String.class))
                .as("a unica bolsa permanece alocada uma unica vez")
                .isEqualTo("ALOCADA");
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM eventos_rastreabilidade WHERE status_novo = 'ALOCADA'",
                Integer.class))
                .as("a rastreabilidade registra uma unica atribuicao da bolsa")
                .isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM requisicoes WHERE status = 'ALOCADA'", Integer.class))
                .as("somente uma requisicao recebe a bolsa")
                .isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM requisicoes WHERE status = 'NA_FILA'", Integer.class))
                .as("a requisicao perdedora continua elegivel para nova tentativa")
                .isEqualTo(1);
    }
}
