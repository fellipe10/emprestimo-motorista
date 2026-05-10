package br.com.emprestimosmotoristas.controller;

import br.com.emprestimosmotoristas.entity.Emprestimo;
import br.com.emprestimosmotoristas.service.EmprestimoService;
import br.com.emprestimosmotoristas.service.PagamentoService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;

@Controller
@RequestMapping("/admin/pagamentos")
@RequiredArgsConstructor
public class PagamentoController {
    
    private final PagamentoService pagamentoService;
    private final EmprestimoService emprestimoService;
    
    // ── LISTAGEM GERAL ────────────────────────────
    @GetMapping
    public String listar(
            @RequestParam(required = false) Long emprestimoId,
            Model model
                        ) {
        var pagamentos = emprestimoId != null
                         ? pagamentoService.listarPorEmprestimo(emprestimoId)
                         : pagamentoService.listarTodos();
        
        model.addAttribute("pagamentos", pagamentos);
        model.addAttribute("emprestimoFiltro", emprestimoId);
        model.addAttribute("pageTitle", "Pagamentos");
        model.addAttribute("activePage", "pagamentos");
        return "admin/pagamento/lista";
    }
    
    // ── PENDENTES ─────────────────────────────────
    @GetMapping("/pendentes")
    public String pendentes(Model model) {
        model.addAttribute("pagamentos", pagamentoService.listarPendentes());
        model.addAttribute("pageTitle", "Pagamentos Pendentes");
        model.addAttribute("activePage", "pendentes");
        return "admin/pagamento/pendentes";
    }
    
    // ── FORM NOVO PAGAMENTO ───────────────────────
    @GetMapping("/novo")
    public String formNovo(
            @RequestParam(required = false) Long emprestimoId,
            Model model
                          ) {
        Emprestimo emprestimo = emprestimoId != null
                                ? emprestimoService.buscarPorId(emprestimoId)
                                : null;
        
        model.addAttribute("emprestimo", emprestimo);
        model.addAttribute("pageTitle", "Registrar Pagamento");
        model.addAttribute("activePage", "pagamentos");
        return "admin/pagamento/novo";
    }
    
    // ── REGISTRAR PAGAMENTO ───────────────────────
    @PostMapping("/novo")
    public String registrar(
            @RequestParam Long emprestimoId,
            @RequestParam BigDecimal valor,
            @RequestParam(required = false) String observacoes,
            RedirectAttributes redirect
                           ) {
        try {
            pagamentoService.registrar(emprestimoId, valor, observacoes);
            redirect.addFlashAttribute("successMsg", "Pagamento registrado! Aguardando confirmação.");
        } catch (RuntimeException e) {
            redirect.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/admin/pagamentos/pendentes";
    }
    
    // ── CONFIRMAR ─────────────────────────────────
    @PostMapping("/{id}/confirmar")
    public String confirmar(@PathVariable Long id, RedirectAttributes redirect) {
        try {
            pagamentoService.confirmar(id);
            redirect.addFlashAttribute("successMsg", "Pagamento confirmado e saldo atualizado!");
        } catch (RuntimeException e) {
            redirect.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/admin/pagamentos/pendentes";
    }
    
    // ── CANCELAR ──────────────────────────────────
    @PostMapping("/{id}/cancelar")
    public String cancelar(@PathVariable Long id, RedirectAttributes redirect) {
        try {
            pagamentoService.cancelar(id);
            redirect.addFlashAttribute("successMsg", "Pagamento cancelado.");
        } catch (RuntimeException e) {
            redirect.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/admin/pagamentos/pendentes";
    }
}