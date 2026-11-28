package br.com.emprestimosmotoristas.controller;

import jakarta.servlet.http.HttpServletRequest;

final class RequisicaoUtil {
    
    private RequisicaoUtil() {}
    
    /** IP do cliente (considera proxy/reverse-proxy via X-Forwarded-For). */
    static String ipCliente(HttpServletRequest request) {
        String xff = request.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            return xff.split(",")[0].trim();
        }
        String real = request.getHeader("X-Real-IP");
        if (real != null && !real.isBlank()) return real.trim();
        return request.getRemoteAddr();
    }
}
