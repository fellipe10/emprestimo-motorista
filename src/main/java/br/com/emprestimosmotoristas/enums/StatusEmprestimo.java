package br.com.emprestimosmotoristas.enums;

public enum StatusEmprestimo {
    ATIVO,      // em dia
    ATRASADO,   // tem parcela vencida e não paga
    VENCIDO,    // atraso superior ao limite: saldo inteiro cobrado de uma vez (vencimento antecipado)
    QUITADO,
    CANCELADO
}
