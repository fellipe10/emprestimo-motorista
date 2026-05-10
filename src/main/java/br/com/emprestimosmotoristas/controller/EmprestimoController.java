package br.com.emprestimosmotoristas.controller;

import br.com.emprestimosmotoristas.entity.Emprestimo;
import br.com.emprestimosmotoristas.enums.StatusEmprestimo;
import br.com.emprestimosmotoristas.service.EmprestimoService;
import br.com.emprestimosmotoristas.service.MotoristaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping({"/admin/emprestimo", "/admin/emprestimos"})
@RequiredArgsConstructor
public class EmprestimoController {
    
    private final EmprestimoService emprestimoService;
    private final MotoristaService motoristaService;
    
    @GetMapping
    public String listar(
            @RequestParam(required = false) Long motoristaId,
            @RequestParam(required = false) StatusEmprestimo status,
            Model model
                        ) {
        var emprestimos = motoristaId != null
                          ? emprestimoService.listarPorMotorista(motoristaId)
                          : status != null
                            ? emprestimoService.listarPorStatus(status)
                            : emprestimoService.listarTodos();
        
        model.addAttribute("emprestimos", emprestimos);
        model.addAttribute("motoristas", motoristaService.listarAtivos());
        model.addAttribute("statusList", StatusEmprestimo.values());
        model.addAttribute("statusFiltro", status);
        model.addAttribute("motoristaFiltro", motoristaId);
        model.addAttribute("pageTitle", "Empréstimos");
        model.addAttribute("activePage", "emprestimos");
        
        return "admin/emprestimo/lista";
    }
    
    @GetMapping("/novo")
    public String formNovo(
            @RequestParam(required = false) Long motoristaId,
            Model model
                          ) {
        model.addAttribute("emprestimo", new Emprestimo());
        model.addAttribute("motoristas", motoristaService.listarAtivos());
        model.addAttribute("motoristaPreSelecionado", motoristaId);
        model.addAttribute("pageTitle", "Novo Empréstimo");
        model.addAttribute("activePage", "emprestimos");
        
        return "admin/emprestimo/form";
    }
    
    @PostMapping("/novo")
    public String salvar(
            @Valid @ModelAttribute("emprestimo") Emprestimo emprestimo,
            BindingResult result,
            @RequestParam Long motoristaId,
            Model model,
            RedirectAttributes redirect
                        ) {
        if (result.hasErrors()) {
            model.addAttribute("motoristas", motoristaService.listarAtivos());
            model.addAttribute("motoristaPreSelecionado", motoristaId);
            model.addAttribute("pageTitle", "Novo Empréstimo");
            model.addAttribute("activePage", "emprestimos");
            
            return "admin/emprestimo/form";
        }
        
        try {
            emprestimoService.criar(emprestimo, motoristaId);
            redirect.addFlashAttribute("successMsg", "Empréstimo criado com sucesso!");
        } catch (RuntimeException e) {
            model.addAttribute("errorMsg", e.getMessage());
            model.addAttribute("motoristas", motoristaService.listarAtivos());
            model.addAttribute("motoristaPreSelecionado", motoristaId);
            model.addAttribute("pageTitle", "Novo Empréstimo");
            model.addAttribute("activePage", "emprestimos");
            
            return "admin/emprestimo/form";
        }
        
        return "redirect:/admin/emprestimos";
    }
    
    @GetMapping("/{id}")
    public String detalhe(@PathVariable Long id, Model model) {
        model.addAttribute("emprestimo", emprestimoService.buscarPorId(id));
        model.addAttribute("pageTitle", "Detalhe do Empréstimo");
        model.addAttribute("activePage", "emprestimos");
        
        return "admin/emprestimo/detalhe";
    }
    
    @PostMapping("/{id}/cancelar")
    public String cancelar(@PathVariable Long id, RedirectAttributes redirect) {
        try {
            emprestimoService.cancelar(id);
            redirect.addFlashAttribute("successMsg", "Empréstimo cancelado.");
        } catch (RuntimeException e) {
            redirect.addFlashAttribute("errorMsg", e.getMessage());
        }
        
        return "redirect:/admin/emprestimos";
    }
}