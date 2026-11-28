package br.com.emprestimosmotoristas.controller;

import br.com.emprestimosmotoristas.service.UsuarioAdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/administradores")
@RequiredArgsConstructor
public class AdministradorController {

    private final UsuarioAdminService usuarioAdminService;

    @GetMapping
    public String listar(Model model, Authentication auth) {
        model.addAttribute("admins", usuarioAdminService.listarAdmins());
        model.addAttribute("usernameLogado", auth.getName());
        model.addAttribute("senhaMinima", UsuarioAdminService.SENHA_MINIMA_ADMIN);
        model.addAttribute("pageTitle", "Administradores");
        model.addAttribute("paginaAtiva", "administradores");
        return "admin/administradores";
    }

    @PostMapping("/novo")
    public String criar(@RequestParam String nome,
                        @RequestParam String username,
                        @RequestParam String senha,
                        @RequestParam String confirmacao,
                        RedirectAttributes redirect) {
        try {
            var admin = usuarioAdminService.criarAdmin(nome, username, senha, confirmacao);
            redirect.addFlashAttribute("successMsg",
                    "Administrador \"" + admin.getNome() + "\" cadastrado. Login: " + admin.getUsername());
        } catch (RuntimeException e) {
            redirect.addFlashAttribute("errorMsg", e.getMessage());
            redirect.addFlashAttribute("nomeDigitado", nome);
            redirect.addFlashAttribute("usernameDigitado", username);
        }
        return "redirect:/admin/administradores";
    }

    @PostMapping("/{id}/alternar-ativo")
    public String alternarAtivo(@PathVariable Long id, Authentication auth, RedirectAttributes redirect) {
        try {
            var u = usuarioAdminService.alternarAtivo(id, auth.getName());
            redirect.addFlashAttribute("successMsg",
                    u.isAtivo() ? "Acesso de " + u.getNome() + " reativado." : "Acesso de " + u.getNome() + " desativado.");
        } catch (RuntimeException e) {
            redirect.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/admin/administradores";
    }

    @PostMapping("/{id}/redefinir-senha")
    public String redefinirSenha(@PathVariable Long id,
                                 @RequestParam String novaSenha,
                                 @RequestParam String confirmacao,
                                 RedirectAttributes redirect) {
        try {
            usuarioAdminService.redefinirSenhaAdmin(id, novaSenha, confirmacao);
            redirect.addFlashAttribute("successMsg", "Senha redefinida. Passe a nova senha para o administrador.");
        } catch (RuntimeException e) {
            redirect.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/admin/administradores";
    }
}
