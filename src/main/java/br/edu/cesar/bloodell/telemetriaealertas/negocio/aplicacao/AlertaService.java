package br.edu.cesar.bloodell.telemetriaealertas.negocio.aplicacao;

import br.edu.cesar.bloodell.suporte.negocio.aplicacao.AcessoUnidade;
import br.edu.cesar.bloodell.telemetriaealertas.dados.orm.Alerta;
import br.edu.cesar.bloodell.telemetriaealertas.negocio.dominio.NivelAlerta;
import br.edu.cesar.bloodell.telemetriaealertas.apresentacao.AlertaDtos.AlertaResposta;
import br.edu.cesar.bloodell.telemetriaealertas.dados.AlertaRepositoryJpa;
import br.edu.cesar.bloodell.config.PropriedadesBloodell;
import br.edu.cesar.bloodell.telemetriaealertas.dados.orm.LeituraTelemetria;
import br.edu.cesar.bloodell.telemetriaealertas.dados.LeituraTelemetriaRepositoryJpa;
import br.edu.cesar.bloodell.suporte.negocio.dominio.StatusVeiculo;
import br.edu.cesar.bloodell.suporte.dados.orm.Veiculo;
import br.edu.cesar.bloodell.suporte.dados.VeiculoRepositoryJpa;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AlertaService {

    private final AcessoUnidade acesso;

    private static final String TIPO_FALHA_COMUNICACAO = "FALHA_COMUNICACAO";

    private final AlertaRepositoryJpa alertas;
    private final VeiculoRepositoryJpa veiculos;
    private final LeituraTelemetriaRepositoryJpa leituras;
    private final PropriedadesBloodell propriedades;

    public AlertaService(AlertaRepositoryJpa alertas,
                         VeiculoRepositoryJpa veiculos,
                         LeituraTelemetriaRepositoryJpa leituras,
                         PropriedadesBloodell propriedades, AcessoUnidade acesso) {
        this.acesso = acesso;
        this.alertas = alertas;
        this.veiculos = veiculos;
        this.leituras = leituras;
        this.propriedades = propriedades;
    }

    @Transactional
    public List<AlertaResposta> listarAtivos() {
        detectarFalhasDeComunicacao();
        return acesso.filtrar(alertas.listarAbertos()).stream()
                .map(alerta -> new AlertaResposta(
                    alerta.getId(),
                    alerta.getTipo(),
                    alerta.getNivel().name(),
                    alerta.getMensagem(),
                    alerta.getVeiculoId(),
                    alerta.getEntregaId(),
                    alerta.getBolsaId(),
                    alerta.getCriadoEm()))
                .toList();
    }

    private void detectarFalhasDeComunicacao() {
        OffsetDateTime agora = OffsetDateTime.now();
        long limiteSegundos = propriedades.getTelemetria().getTimeoutComunicacaoSegundos();

        for (Veiculo veiculo : acesso.filtrar(veiculos.findByStatusOrderByPlaca(StatusVeiculo.EM_ROTA))) {
            var ultimaLeitura = leituras.findTopByVeiculoIdOrderByRegistradaEmDesc(veiculo.getId());
            boolean semComunicacao = ultimaLeitura.isEmpty()
                    || Duration.between(ultimaLeitura.get().getRegistradaEm(), agora).getSeconds()
                    > limiteSegundos;
            if (!semComunicacao
                    || alertas.existsByTipoAndVeiculoIdAndResolvidoEmIsNull(
                            TIPO_FALHA_COMUNICACAO, veiculo.getId())) {
                continue;
            }

            String detalhe = ultimaLeitura.map(LeituraTelemetria::getRegistradaEm)
                    .map(momento -> "ultima leitura em " + momento)
                    .orElse("nenhuma leitura recebida");
            alertas.save(new Alerta(
                    TIPO_FALHA_COMUNICACAO,
                    NivelAlerta.ATENCAO,
                    "Falha de comunicacao com o veiculo " + veiculo.getPlaca() + ": " + detalhe,
                    veiculo.getId(), null, null));
        }
    }
}
