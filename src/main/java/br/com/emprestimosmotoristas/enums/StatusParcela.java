package br.com.emprestimosmotoristas.enums;

public enum StatusParcela {
    ABERTA,     // ainda não venceu
    ATRASADA,   // passou do horário limite e não foi paga
    PAGA,
    CANCELADA
}
