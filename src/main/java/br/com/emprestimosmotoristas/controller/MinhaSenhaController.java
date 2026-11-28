package br.com.emprestimosmotoristas.controller;

import br.com.emprestimosmotoristas.entity.Usuario;
import br.com.emprestimosmotoristas.repository.UsuarioRepository;
import br.com.emprestimosmotoristas.service.UsuarioAdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Troca da própria senha — vale para admin e motorista. */
@Controller
@RequestMapping("/minha-senha")
@RequiredArgsConstructor
public class MinhaSenhaController {

    private final UsuarioAdminService usuarioAdminService;
    private final UsuarioRepository usuarioRepository;

    @GetMapping
    public String tela(Model model, Authentication auth) {
        Usuario u = usuarioRepository.findByUsername(auth.getName())
                                     .orElseThrow(() -> new IllegalStateException("Usuário não encontrado"));
        model.addAttribute("senhaMinima", usuarioAdminService.senhaMinima(u.getPerfil()));
        model.addAttribute("pageTitle", "Minha senha");
        model.addAttribute("paginaAtiva", "minha-senha");
        return "minha-senha";
    }

    @PostMapping
    public String alterar(@RequestParam String senhaAtual,
                          @RequestParam String novaSenha,
                          @RequestParam String confirmacao,
                          Authentication auth,
                          RedirectAttributes redirect) {
        try {
            usuarioAdminService.alterarMinhaSenha(auth.getName(), senhaAtual, novaSenha, confirmacao);
            redirect.addFlashAttribute("successMsg", "Senha alterada com sucesso! Use a nova senha no próximo login.");
        } catch (RuntimeException e) {
            redirect.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/minha-senha";
    }
}
