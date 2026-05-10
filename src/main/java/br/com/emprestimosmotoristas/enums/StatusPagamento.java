package br.com.emprestimosmotoristas.enums;

public enum StatusPagamento {
    CRIACAO_EMPRESTIMO,
    PAGAMENTO,        // informado, aguardando confirmação
    CONFIRMADO,       // confirmado pelo admin
    ACRESCIMO_ATRASO, // acréscimo lançado
    QUITACAO,         // pagamento que zerou o saldo
    CANCELAMENTO      // pagamento cancelado
}