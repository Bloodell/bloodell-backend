package br.edu.cesar.bloodell.alocacao.negocio.dominio;

/** Registro imutavel da explicacao produzida pela politica de alocacao. */
public record PassoDaDecisao(int ordem, String etapa, String detalhe, String resultado) {
}
