package br.com.emprestimosmotoristas.enums;

public enum StatusFicha {
    RASCUNHO,     // motorista preenchendo
    EM_ANALISE,   // motorista deu o aceite (assinou) e enviou para análise
    APROVADA,     // admin aprovou: empréstimo criado
    REPROVADA,
    CANCELADA
}
