package br.edu.cesar.bloodell.aceitacao;

import static org.assertj.core.api.Assertions.assertThat;

import br.edu.cesar.bloodell.alocacao.negocio.aplicacao.AlocacaoService;
import br.edu.cesar.bloodell.alocacao.negocio.dominio.Alocacao;
import br.edu.cesar.bloodell.alocacao.negocio.dominio.BolsaParaAlocacao;
import br.edu.cesar.bloodell.alocacao.negocio.dominio.CriterioElegibilidade;
import br.edu.cesar.bloodell.alocacao.negocio.dominio.PoliticaFEFOCompativel;
import br.edu.cesar.bloodell.alocacao.negocio.dominio.StatusAlocacao;
import br.edu.cesar.bloodell.alocacao.negocio.dominio.TipoComponente;
import br.edu.cesar.bloodell.alocacao.negocio.dominio.TipoSanguineo;
import br.edu.cesar.bloodell.compartilhado.dominio.CoordenadaGeo;
import br.edu.cesar.bloodell.compartilhado.dominio.Endereco;
import br.edu.cesar.bloodell.doacaoebolsa.dados.BolsaRepositoryJpa;
import br.edu.cesar.bloodell.doacaoebolsa.dados.orm.Bolsa;
import br.edu.cesar.bloodell.doacaoebolsa.negocio.dominio.EstadoBolsa;
import br.edu.cesar.bloodell.estoque.dados.EstoqueItemRepositoryJpa;
import br.edu.cesar.bloodell.estoque.negocio.aplicacao.SincronizadorDeEstoque;
import br.edu.cesar.bloodell.rastreabilidade.dados.EventoRastreabilidadeRepositoryJpa;
import br.edu.cesar.bloodell.requisicao.dados.RequisicaoRepositoryJpa;
import br.edu.cesar.bloodell.requisicao.dados.orm.ItemRequisicao;
import br.edu.cesar.bloodell.requisicao.dados.orm.Requisicao;
import br.edu.cesar.bloodell.requisicao.negocio.dominio.Prioridade;
import br.edu.cesar.bloodell.requisicao.negocio.dominio.StatusRequisicao;
import br.edu.cesar.bloodell.suporte.dados.UnidadeRepositoryJpa;
import br.edu.cesar.bloodell.suporte.dados.orm.Hemocentro;
import br.edu.cesar.bloodell.suporte.dados.orm.Hospital;
import br.edu.cesar.bloodell.suporte.dados.orm.Unidade;
import io.cucumber.datatable.DataTable;
import io.cucumber.java.pt.Dado;
import io.cucumber.java.pt.Entao;
import io.cucumber.java.pt.Quando;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

/** Steps do cenário R3; a decisão de elegibilidade é determinística e o efeito é persistido pelo serviço real. */
public class PassosDaAlocacaoElegibilidade {

    @Autowired private AlocacaoService alocacaoService;
    @Autowired private UnidadeRepositoryJpa unidades;
    @Autowired private BolsaRepositoryJpa bolsas;
    @Autowired private RequisicaoRepositoryJpa requisicoes;
    @Autowired private EventoRastreabilidadeRepositoryJpa eventos;
    @Autowired private EstoqueItemRepositoryJpa estoque;
    @Autowired private SincronizadorDeEstoque sincronizadorDeEstoque;
    @Autowired private TransactionTemplate transacao;

    private Unidade hemocentro;
    private Requisicao requisicao;
    private LocalDate dataAtual;
    private final List<Bolsa> bolsasDoCenario = new ArrayList<>();
    private Alocacao alocacaoDoDominio;
    private List<String> codigosAlocados;

    @Dado("que existe a requisição sintética {string} com status {string} pedindo {int} {string} tipo {string}")
    public void existeRequisicaoSintetica(String codigo, String status, int quantidade, String componente, String tipo) {
        Unidade hospital = unidades.save(new Hospital("HOS-01", endereco(), new CoordenadaGeo(-8.06, -34.88)));
        requisicao = new Requisicao(codigo, hospital, Prioridade.URGENTE);
        requisicao.adicionarItem(new ItemRequisicao(requisicao,
                br.edu.cesar.bloodell.compartilhado.dominio.TipoComponente.valueOf(componente),
                br.edu.cesar.bloodell.compartilhado.dominio.TipoSanguineo.doTextoCompacto(tipo), quantidade));
        requisicao.entrarNaFila();
        assertThat(requisicao.getStatus().name()).isEqualTo(status);
        requisicao = requisicoes.save(requisicao);
    }

    @Dado("existem no estoque do hemocentro {string} as bolsas sintéticas \\(tipo {string}, {string}\\):")
    public void existemBolsasNoEstoque(String nomeHemocentro, String tipo, String componente, DataTable tabela) {
        hemocentro = unidades.save(new Hemocentro(nomeHemocentro, endereco(), new CoordenadaGeo(-8.05, -34.88)));
        long sequencia = 1;
        for (Map<String, String> linha : tabela.asMaps(String.class, String.class)) {
            LocalDate validade = LocalDate.parse(linha.get("validade"));
            Bolsa bolsa = new Bolsa(linha.get("codigo"),
                    br.edu.cesar.bloodell.compartilhado.dominio.TipoSanguineo.doTextoCompacto(tipo),
                    br.edu.cesar.bloodell.compartilhado.dominio.TipoComponente.valueOf(componente),
                    validade.minusDays(10), validade, hemocentro, null, sequencia++);
            bolsa.armazenar();
            assertThat(bolsa.getStatus().name()).isEqualTo(linha.get("estado"));
            Bolsa persistida = bolsas.save(bolsa);
            transacao.executeWithoutResult(ignorado -> sincronizadorDeEstoque.registrarEntrada(persistida));
            bolsasDoCenario.add(persistida);
        }
        int quantidadeEmEstoque = estoque.findByUnidadeIdAndComponenteAndTipoSanguineo_AboAndTipoSanguineo_Rh(
                hemocentro.getId(), br.edu.cesar.bloodell.compartilhado.dominio.TipoComponente.valueOf(componente),
                br.edu.cesar.bloodell.compartilhado.dominio.Abo.doTexto("O"),
                br.edu.cesar.bloodell.compartilhado.dominio.Rh.doTexto("+"))
                .orElseThrow()
                .getQuantidade();
        assertThat(quantidadeEmEstoque).isEqualTo(tabela.height() - 1);
    }

    @Dado("a data atual do sistema é {string}")
    public void aDataAtualDoSistemaE(String data) {
        dataAtual = LocalDate.parse(data);
        CriterioElegibilidade criterio = new CriterioElegibilidade(
                new TipoSanguineo("O", "+"), new TipoComponente("CONCENTRADO_HEMACIAS"), 1);
        List<BolsaParaAlocacao> candidatas = bolsasDoCenario.stream()
                .map(bolsa -> new BolsaParaAlocacao(
                        UUID.nameUUIDFromBytes(bolsa.getCodigo().getBytes()), bolsa.getStatus(), bolsa.getDataValidade(),
                        new TipoSanguineo("O", "+"), new TipoComponente("CONCENTRADO_HEMACIAS")))
                .toList();
        BolsaParaAlocacao escolhida = new PoliticaFEFOCompativel()
                .selecionar(candidatas, criterio, dataAtual)
                .orElseThrow();
        alocacaoDoDominio = new Alocacao(UUID.nameUUIDFromBytes(requisicao.getCodigo().getBytes()),
                StatusRequisicao.NA_FILA, criterio);
        alocacaoDoDominio.reservar(escolhida, dataAtual);
        alocacaoDoDominio.confirmar();
    }

    @Quando("o operador solicita o processamento da requisição {string}")
    public void operadorSolicitaProcessamento(String codigo) {
        assertThat(requisicao.getCodigo()).isEqualTo(codigo);
        codigosAlocados = alocacaoService.processar(requisicao.getId(), dataAtual).bolsas().stream()
                .map(resposta -> resposta.codigo())
                .toList();
    }

    @Entao("a alocação deve ser {string} contendo apenas {string}")
    public void alocacaoConfirmadaComApenas(String status, String codigo) {
        assertThat(alocacaoDoDominio.status()).isEqualTo(StatusAlocacao.valueOf(status));
        assertThat(alocacaoDoDominio.itens()).hasSize(1);
        assertThat(codigosAlocados).containsExactly(codigo);
    }

    @Entao("o estado de {string} deve passar para {string} com registro de rastreabilidade vinculado à {string}")
    public void bolsaPossuiRastreabilidade(String codigoBolsa, String estado, String codigoRequisicao) {
        Bolsa bolsa = bolsas.findByCodigo(codigoBolsa).orElseThrow();
        assertThat(bolsa.getStatus()).isEqualTo(EstadoBolsa.valueOf(estado));
        assertThat(eventos.listarDoMaisRecente(bolsa.getId()))
                .anySatisfy(evento -> {
                    assertThat(evento.getRequisicaoId()).isEqualTo(requisicao.getId());
                    assertThat(evento.getStatusNovo()).isEqualTo(EstadoBolsa.ALOCADA);
                });
        assertThat(requisicao.getCodigo()).isEqualTo(codigoRequisicao);
    }

    private Endereco endereco() {
        return new Endereco("Rua Aceitação", "1", "Centro", "Recife", "PE", "50000-000");
    }
}
