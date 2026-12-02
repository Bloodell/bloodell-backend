package br.edu.cesar.bloodell.suporte.negocio.aplicacao;

import br.edu.cesar.bloodell.suporte.negocio.aplicacao.AcessoUnidade;
import br.edu.cesar.bloodell.aed.contratos.BolsaAed;
import br.edu.cesar.bloodell.aed.contratos.EventoAed;
import br.edu.cesar.bloodell.aed.contratos.RequisicaoAed;
import br.edu.cesar.bloodell.aed.u1.FilaRequisicoes;
import br.edu.cesar.bloodell.aed.u1.ListaEstoque;
import br.edu.cesar.bloodell.aed.u1.PilhaHistorico;
import br.edu.cesar.bloodell.suporte.apresentacao.AlgoritmoDtos.NoDaFila;
import br.edu.cesar.bloodell.suporte.apresentacao.AlgoritmoDtos.NoDaLista;
import br.edu.cesar.bloodell.suporte.apresentacao.AlgoritmoDtos.NoDaPilha;
import br.edu.cesar.bloodell.suporte.apresentacao.AlgoritmoDtos.SituacaoDoModuloAed;
import br.edu.cesar.bloodell.suporte.apresentacao.AlgoritmoDtos.SnapshotDaFila;
import br.edu.cesar.bloodell.suporte.apresentacao.AlgoritmoDtos.SnapshotDaLista;
import br.edu.cesar.bloodell.suporte.apresentacao.AlgoritmoDtos.SnapshotDaPilha;
import br.edu.cesar.bloodell.doacaoebolsa.dados.orm.Bolsa;
import br.edu.cesar.bloodell.doacaoebolsa.dados.BolsaRepositoryJpa;
import br.edu.cesar.bloodell.rastreabilidade.dados.orm.EventoRastreabilidade;
import br.edu.cesar.bloodell.rastreabilidade.dados.EventoRastreabilidadeRepositoryJpa;
import br.edu.cesar.bloodell.requisicao.negocio.aplicacao.RequisicaoService;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AlgoritmoService {

    private final AcessoUnidade acesso;

    private static final int LIMITE_DE_EVENTOS_NA_PILHA = 50;

    private final BolsaRepositoryJpa bolsas;
    private final EventoRastreabilidadeRepositoryJpa eventos;
    private final RequisicaoService requisicaoService;

    public AlgoritmoService(BolsaRepositoryJpa bolsas,
                            EventoRastreabilidadeRepositoryJpa eventos,
                            RequisicaoService requisicaoService, AcessoUnidade acesso) {
        this.acesso = acesso;
        this.bolsas = bolsas;
        this.eventos = eventos;
        this.requisicaoService = requisicaoService;
    }

    @Transactional(readOnly = true)
    public SnapshotDaLista estoque(Long unidadeId) {
        if (unidadeId != null) acesso.exigir(unidadeId);
        ListaEstoque lista = new ListaEstoque();
        List<Bolsa> doBanco = unidadeId == null
                ? bolsas.listarTodasNaOrdemDeChegada()
                : bolsas.listarPorUnidadeNaOrdemDeChegada(unidadeId);
        for (Bolsa bolsa : acesso.filtrar(doBanco)) {
            lista.inserir(new BolsaAed(bolsa.getCodigo(), bolsa.getTipoSanguineo().formatado(),
                    bolsa.getComponente().name(), bolsa.getDataValidade().toString(),
                    bolsa.getSequenciaEntrada(), bolsa.getStatus().name()));
        }

        BolsaAed[] nos = lista.paraVetor();
        List<NoDaLista> conteudo = new ArrayList<>(nos.length);
        for (int indice = 0; indice < nos.length; indice++) {
            BolsaAed bolsa = nos[indice];
            conteudo.add(new NoDaLista(indice + 1, bolsa.getCodigo(), bolsa.getTipoSanguineo(),
                    bolsa.getComponente(), bolsa.getDataValidade(), bolsa.getStatus(),
                    bolsa.getSequenciaEntrada()));
        }
        return new SnapshotDaLista("ListaEstoque (lista simplesmente encadeada, nos manuais)",
                "ordem de chegada", lista.tamanho(), OffsetDateTime.now(),
                "A ordem e a de chegada. Ordenar por validade seria FEFO, conteudo da Unidade 2.",
                conteudo);
    }

    @Transactional(readOnly = true)
    public SnapshotDaFila fila() {
        FilaRequisicoes fila = requisicaoService.montarFilaAPartirDoBanco();
        RequisicaoAed[] nos = fila.paraVetor();
        List<NoDaFila> conteudo = new ArrayList<>(nos.length);
        for (int indice = 0; indice < nos.length; indice++) {
            RequisicaoAed item = nos[indice];
            conteudo.add(new NoDaFila(indice + 1, item.getCodigo(), item.getHospital(),
                    item.getPrioridade(), item.getSequenciaChegada()));
        }
        return new SnapshotDaFila("FilaRequisicoes (tres filas FIFO encadeadas, uma por prioridade)",
                "EMERGENCIA, depois URGENTE, depois ELETIVA; dentro de cada uma, ordem de chegada",
                fila.tamanho(), OffsetDateTime.now(),
                "Prioridade ordena REQUISICOES. Nao confundir com FEFO, que ordena BOLSAS (Unidade 2).",
                conteudo);
    }

    @Transactional(readOnly = true)
    public SnapshotDaPilha historico() {
        // O banco e a fonte de verdade; a pilha e somente uma projecao em memoria
        // para exibir os eventos persistidos em LIFO sem alterar o historico.
        PilhaHistorico pilha = new PilhaHistorico();
        List<EventoRastreabilidade> cronologicos = acesso.filtrar(eventos.listarNaOrdemCronologica());
        int inicio = Math.max(0, cronologicos.size() - LIMITE_DE_EVENTOS_NA_PILHA);
        for (int indice = inicio; indice < cronologicos.size(); indice++) {
            EventoRastreabilidade evento = cronologicos.get(indice);
            pilha.empilhar(new EventoAed(
                    evento.getBolsa().getCodigo(),
                    evento.getStatusAnterior() == null ? null : evento.getStatusAnterior().name(),
                    evento.getStatusNovo().name(),
                    evento.getOcorridoEm().toString()));
        }

        EventoAed[] nos = pilha.paraVetor();
        List<NoDaPilha> conteudo = new ArrayList<>(nos.length);
        for (int indice = 0; indice < nos.length; indice++) {
            EventoAed evento = nos[indice];
            conteudo.add(new NoDaPilha(indice + 1, evento.getCodigoBolsa(),
                    evento.getStatusAnterior(), evento.getStatusNovo(), evento.getOcorridoEm()));
        }
        return new SnapshotDaPilha("PilhaHistorico (pilha encadeada, nos manuais)",
                "LIFO: do evento mais recente para o mais antigo", pilha.tamanho(),
                OffsetDateTime.now(),
                "Representacao em memoria dos ultimos " + LIMITE_DE_EVENTOS_NA_PILHA
                        + " eventos. O historico persistido e imutavel e nao e apagado por desempilhar.",
                conteudo);
    }

    public SituacaoDoModuloAed situacao() {
        return new SituacaoDoModuloAed(
                "U1",
                List.of("ListaEstoque (lista)", "FilaRequisicoes (fila)", "PilhaHistorico (pilha)",
                        "Roteirizador (vizinho mais proximo; AED-U2)",
                        "paridade C11 <-> Java das tres estruturas U1"),
                List.of("MatrizCompatibilidade (ABO/Rh)", "FefoSeletor (insercao ordenada)",
                        "IndiceEstoqueHash (tabela hash manual)"),
                "Os itens pendentes existem apenas como interface e stub que lanca "
                        + "UnsupportedOperationException. Nenhuma linha deles foi implementada.");
    }
}
