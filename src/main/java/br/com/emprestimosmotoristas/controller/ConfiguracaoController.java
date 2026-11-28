package br.com.emprestimosmotoristas.controller;

import br.com.emprestimosmotoristas.service.ConfiguracaoService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/configuracoes")
@RequiredArgsConstructor
public class ConfiguracaoController {

    private final ConfiguracaoService configuracaoService;

    @GetMapping
    public String tela(Model model) {
        model.addAttribute("config", configuracaoService.atual());
        model.addAttribute("chaveAtual", configuracaoService.getChavePixPagamento());
        model.addAttribute("emAbertoComChaveDiferente", configuracaoService.contarEmAbertoComChaveDiferente());
        model.addAttribute("tamanhoMaximo", ConfiguracaoService.TAMANHO_MAXIMO_CHAVE);
        model.addAttribute("pageTitle", "Configurações");
        model.addAttribute("paginaAtiva", "configuracoes");
        return "admin/configuracoes";
    }

    @PostMapping("/chave-pix")
    public String salvarChavePix(@RequestParam("chavePixPagamento") String chavePixPagamento,
                                 @RequestParam(value = "aplicarNosEmAberto", defaultValue = "false") boolean aplicarNosEmAberto,
                                 Authentication auth,
                                 RedirectAttributes redirect) {
        try {
            int alterados = configuracaoService.salvarChavePix(chavePixPagamento, aplicarNosEmAberto, auth.getName());
            String msg = "Chave PIX salva! Ela já vale para novas fichas e novos empréstimos.";
            if (aplicarNosEmAberto) {
                msg += alterados == 0
                       ? " Nenhum empréstimo em aberto precisou ser alterado."
                       : " " + alterados + " empréstimo(s) em aberto atualizado(s).";
            }
            redirect.addFlashAttribute("successMsg", msg);
        } catch (RuntimeException e) {
            redirect.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/admin/configuracoes";
    }
}
