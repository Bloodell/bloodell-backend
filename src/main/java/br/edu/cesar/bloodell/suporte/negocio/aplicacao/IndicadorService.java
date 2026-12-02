package br.edu.cesar.bloodell.suporte.negocio.aplicacao;

import br.edu.cesar.bloodell.suporte.negocio.aplicacao.AcessoUnidade;
import br.edu.cesar.bloodell.doacaoebolsa.dados.orm.Bolsa;
import br.edu.cesar.bloodell.doacaoebolsa.negocio.dominio.EstadoBolsa;
import br.edu.cesar.bloodell.doacaoebolsa.dados.BolsaRepositoryJpa;
import br.edu.cesar.bloodell.suporte.apresentacao.IndicadorDtos.ContagemPorCategoria;
import br.edu.cesar.bloodell.suporte.apresentacao.IndicadorDtos.IndicadorDemandaResposta;
import br.edu.cesar.bloodell.suporte.apresentacao.IndicadorDtos.IndicadorEstoqueResposta;
import br.edu.cesar.bloodell.suporte.apresentacao.IndicadorDtos.IndicadorTemposResposta;
import br.edu.cesar.bloodell.requisicao.dados.orm.Requisicao;
import br.edu.cesar.bloodell.requisicao.negocio.dominio.StatusRequisicao;
import br.edu.cesar.bloodell.requisicao.dados.RequisicaoRepositoryJpa;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class IndicadorService {

    private final AcessoUnidade acesso;

    private static final String AVISO =
            "Dados 100% sinteticos, gerados pelo proprio sistema. Sem informacao real de doador ou paciente.";

    private final BolsaRepositoryJpa bolsas;
    private final RequisicaoRepositoryJpa requisicoes;

    public IndicadorService(BolsaRepositoryJpa bolsas, RequisicaoRepositoryJpa requisicoes, AcessoUnidade acesso) {
        this.acesso = acesso;
        this.bolsas = bolsas;
        this.requisicoes = requisicoes;
    }

    @Transactional(readOnly = true)
    public IndicadorEstoqueResposta estoque() {
        Map<String, Long> porTipo = new LinkedHashMap<>();
        Map<String, Long> porComponente = new LinkedHashMap<>();
        long total = 0;

        for (Bolsa bolsa : acesso.filtrar(bolsas.listarTodasNaOrdemDeChegada())) {
            if (bolsa.getStatus() != EstadoBolsa.DISPONIVEL) {
                continue;
            }
            total++;
            porTipo.merge(bolsa.getTipoSanguineo().formatado(), 1L, Long::sum);
            porComponente.merge(bolsa.getComponente().name(), 1L, Long::sum);
        }

        return new IndicadorEstoqueResposta(AVISO, total, converter(porTipo), converter(porComponente),
                EstatisticaDescritiva.de(valores(porTipo)));
    }

    @Transactional(readOnly = true)
    public IndicadorDemandaResposta demanda() {
        Map<String, Long> porHospital = new LinkedHashMap<>();
        Map<String, Long> porPrioridade = new LinkedHashMap<>();
        List<Requisicao> todas = acesso.filtrar(requisicoes.findAll());

        for (Requisicao requisicao : todas) {
            porHospital.merge(requisicao.getHospital().getNome(), 1L, Long::sum);
            porPrioridade.merge(requisicao.getPrioridade().name(), 1L, Long::sum);
        }

        return new IndicadorDemandaResposta(AVISO, todas.size(), converter(porHospital),
                converter(porPrioridade), EstatisticaDescritiva.de(valores(porHospital)));
    }

    @Transactional(readOnly = true)
    public IndicadorTemposResposta tempos() {
        List<Double> minutos = new ArrayList<>();
        long atendidas = 0;

        for (Requisicao requisicao : acesso.filtrar(requisicoes.findAll())) {
            if (requisicao.getAtendidaEm() == null) {
                continue;
            }
            atendidas++;
            double duracao = Duration.between(requisicao.getCriadaEm(), requisicao.getAtendidaEm()).toMillis()
                    / 60000.0;
            minutos.add(duracao);
        }

        double[] valores = new double[minutos.size()];
        for (int indice = 0; indice < minutos.size(); indice++) {
            valores[indice] = minutos.get(indice);
        }

        return new IndicadorTemposResposta(AVISO, "minutos", atendidas,
                acesso.filtrar(requisicoes.listarNaOrdemDeChegada(StatusRequisicao.NA_FILA)).size(),
                EstatisticaDescritiva.de(valores));
    }

    private List<ContagemPorCategoria> converter(Map<String, Long> contagens) {
        return contagens.entrySet().stream()
                .map(entrada -> new ContagemPorCategoria(entrada.getKey(), entrada.getValue()))
                .toList();
    }

    private double[] valores(Map<String, Long> contagens) {
        return contagens.values().stream()
                .mapToDouble(Long::doubleValue)
                .toArray();
    }
}
