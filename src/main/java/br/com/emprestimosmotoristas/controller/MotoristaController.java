package br.com.emprestimosmotoristas.controller;

import br.com.emprestimosmotoristas.entity.Motorista;
import br.com.emprestimosmotoristas.service.MotoristaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/motoristas")
@RequiredArgsConstructor
public class MotoristaController {

    private final MotoristaService motoristaService;

    @GetMapping
    public String listar(Model model) {
        model.addAttribute("motoristas", motoristaService.listarTodos());
        model.addAttribute("pageTitle", "Motoristas");
        model.addAttribute("paginaAtiva", "motoristas");
        return "admin/motoristas/lista";
    }

    @GetMapping("/novo")
    public String formNovo(Model model) {
        prepararForm(model, new Motorista(), false);
        return "admin/motoristas/form";
    }

    @PostMapping("/novo")
    public String salvar(
            @Valid @ModelAttribute("motorista") Motorista motorista,
            BindingResult result,
            @RequestParam(required = false) String senhaAcesso,
            Model model,
            RedirectAttributes redirect) {

        if (result.hasErrors()) {
            prepararForm(model, motorista, false);
            return "admin/motoristas/form";
        }

        try {
            motoristaService.salvar(motorista, senhaAcesso);
            redirect.addFlashAttribute("successMsg", "Motorista cadastrado com sucesso!");
            return "redirect:/admin/motoristas";
        } catch (RuntimeException e) {
            model.addAttribute("errorMsg", e.getMessage());
            prepararForm(model, motorista, false);
            return "admin/motoristas/form";
        }
    }

    @GetMapping("/{id}/editar")
    public String formEditar(@PathVariable Long id, Model model) {
        prepararForm(model, motoristaService.buscarPorId(id), true);
        return "admin/motoristas/form";
    }

    @PostMapping("/{id}/editar")
    public String atualizar(
            @PathVariable Long id,
            @Valid @ModelAttribute("motorista") Motorista motorista,
            BindingResult result,
            Model model,
            RedirectAttributes redirect) {

        if (result.hasErrors()) {
            // O id vem da URL: sem isso a action do formulário ficava sem id ao reexibir
            motorista.setId(id);
            prepararForm(model, motorista, true);
            return "admin/motoristas/form";
        }

        try {
            motoristaService.atualizar(id, motorista);
            redirect.addFlashAttribute("successMsg", "Motorista atualizado com sucesso!");
            return "redirect:/admin/motoristas";
        } catch (RuntimeException e) {
            motorista.setId(id);
            model.addAttribute("errorMsg", e.getMessage());
            prepararForm(model, motorista, true);
            return "admin/motoristas/form";
        }
    }

    @PostMapping("/{id}/alternar-ativo")
    public String alternarAtivo(@PathVariable Long id, RedirectAttributes redirect) {
        motoristaService.alternarAtivo(id);
        redirect.addFlashAttribute("successMsg", "Status do motorista atualizado!");
        return "redirect:/admin/motoristas";
    }

    private void prepararForm(Model model, Motorista motorista, boolean editando) {
        model.addAttribute("motorista", motorista);
        model.addAttribute("pageTitle", editando ? "Editar Motorista" : "Novo Motorista");
        model.addAttribute("paginaAtiva", "motoristas");
        model.addAttribute("editando", editando);
        model.addAttribute("senhaMinima", MotoristaService.SENHA_MINIMA);
    }
}
