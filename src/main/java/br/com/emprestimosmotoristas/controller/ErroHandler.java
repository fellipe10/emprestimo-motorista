package br.com.emprestimosmotoristas.controller;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.support.RequestContextUtils;

/** Mostra uma página amigável quando alguém tenta acessar algo que não é seu. */
@Slf4j
@ControllerAdvice
public class ErroHandler {

    /** Arquivo maior que o limite: volta para a tela com uma mensagem, em vez de página de erro. */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public String arquivoGrande(HttpServletRequest request) {
        RequestContextUtils.getOutputFlashMap(request)
                           .put("errorMsg", "O comprovante é grande demais (máximo 5 MB). Envie uma foto menor ou um PDF.");
        String uri = request.getRequestURI();
        return uri.startsWith("/admin") ? "redirect:/admin/pagamentos/novo" : "redirect:/motorista/informar-pagamento";
    }
    
    @ExceptionHandler(SecurityException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public String acessoNegado(SecurityException e, Model model) {
        log.warn("Acesso negado: {}", e.getMessage());
        model.addAttribute("mensagem", e.getMessage());
        return "erro/acesso-negado";
    }
}
