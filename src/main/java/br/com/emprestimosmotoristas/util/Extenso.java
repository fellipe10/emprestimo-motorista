package br.com.emprestimosmotoristas.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Formatação em português: moeda (R$ 1.000,00) e valor por extenso ("um mil reais"). */
public final class Extenso {

    private static final String[] UNIDADES = {"", "um", "dois", "três", "quatro", "cinco", "seis", "sete", "oito", "nove",
            "dez", "onze", "doze", "treze", "quatorze", "quinze", "dezesseis", "dezessete", "dezoito", "dezenove"};
    private static final String[] DEZENAS = {"", "", "vinte", "trinta", "quarenta", "cinquenta", "sessenta", "setenta",
            "oitenta", "noventa"};
    private static final String[] CENTENAS = {"", "cento", "duzentos", "trezentos", "quatrocentos", "quinhentos",
            "seiscentos", "setecentos", "oitocentos", "novecentos"};

    private Extenso() {}

    /** "R$ 1.000,00" */
    public static String moeda(BigDecimal valor) {
        if (valor == null) return "R$ 0,00";
        DecimalFormat df = new DecimalFormat("#,##0.00", new DecimalFormatSymbols(new Locale("pt", "BR")));
        return "R$ " + df.format(valor.setScale(2, RoundingMode.HALF_UP));
    }

    /** "um mil reais", "setenta e cinco reais", "cinquenta reais e vinte centavos" */
    public static String reais(BigDecimal valor) {
        if (valor == null) return "";
        valor = valor.setScale(2, RoundingMode.HALF_UP);
        long inteiro = valor.longValue();
        int centavos = valor.remainder(BigDecimal.ONE).movePointRight(2).abs().intValue();

        StringBuilder sb = new StringBuilder();
        if (inteiro > 0) {
            sb.append(numero(inteiro));
            // "um milhão de reais" / "dois milhões de reais"
            if (inteiro % 1_000_000 == 0) sb.append(" de");
            sb.append(inteiro == 1 ? " real" : " reais");
        }
        if (centavos > 0) {
            if (sb.length() > 0) sb.append(" e ");
            sb.append(numero(centavos)).append(centavos == 1 ? " centavo" : " centavos");
        }
        if (sb.length() == 0) sb.append("zero real");
        return sb.toString();
    }

    /** Número inteiro por extenso (até bilhões). Usa "um mil" como no modelo da ficha. */
    public static String numero(long n) {
        if (n == 0) return "zero";
        List<String> partes = new ArrayList<>();
        long bilhoes = n / 1_000_000_000L;
        long milhoes = (n / 1_000_000L) % 1000;
        long milhares = (n / 1000L) % 1000;
        long resto = n % 1000;

        if (bilhoes > 0) partes.add(ate999((int) bilhoes) + (bilhoes == 1 ? " bilhão" : " bilhões"));
        if (milhoes > 0) partes.add(ate999((int) milhoes) + (milhoes == 1 ? " milhão" : " milhões"));
        if (milhares > 0) partes.add(ate999((int) milhares) + " mil");
        if (resto > 0) partes.add(ate999((int) resto));

        if (partes.size() == 1) return partes.get(0);
        // Regra do "e": antes do último grupo quando ele é < 100 ou múltiplo de 100
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < partes.size(); i++) {
            if (i > 0) {
                boolean ultimo = i == partes.size() - 1;
                sb.append(ultimo && (resto < 100 || resto % 100 == 0) && resto > 0 ? " e " : ", ");
            }
            sb.append(partes.get(i));
        }
        return sb.toString().replace(", ", " ").replace("  ", " ");
    }

    private static String ate999(int n) {
        if (n == 100) return "cem";
        int c = n / 100, d = (n % 100) / 10, u = n % 10, du = n % 100;
        List<String> p = new ArrayList<>();
        if (c > 0) p.add(CENTENAS[c]);
        if (du > 0 && du < 20) p.add(UNIDADES[du]);
        else {
            if (d > 0) p.add(DEZENAS[d]);
            if (u > 0) p.add(UNIDADES[u]);
        }
        return String.join(" e ", p);
    }
}
