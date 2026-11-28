package br.com.emprestimosmotoristas.controller;

import br.com.emprestimosmotoristas.enums.StatusEmprestimo;
import br.com.emprestimosmotoristas.service.CobrancaService;
import br.com.emprestimosmotoristas.service.EmprestimoService;
import br.com.emprestimosmotoristas.service.PagamentoService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
@RequestMapping("/admin/atrasos")
@RequiredArgsConstructor
public class AtrasoController {
    
    private final EmprestimoService emprestimoService;
    private final PagamentoService pagamentoService;
    private final CobrancaService cobrancaService;
    
    // ── LISTAGEM ──────────────────────────────────
    // Mostra empréstimos em aberto (VENCIDO, ATRASADO e ATIVO), pois a multa
    // pode ser lançado manualmente pelo admin (além da rotina automática de cobrança).
    @GetMapping
    public String listar(Model model) {
        // Vencidos e atrasados primeiro
        List<StatusEmprestimo> ordem = List.of(StatusEmprestimo.VENCIDO, StatusEmprestimo.ATRASADO, StatusEmprestimo.ATIVO);
        model.addAttribute("emprestimos",
                           emprestimoService.listarEmAberto().stream()
                                            .sorted(java.util.Comparator.comparingInt(e -> ordem.indexOf(e.getStatus())))
                                            .toList());
        model.addAttribute("pageTitle", "Atrasos");
        model.addAttribute("paginaAtiva", "atrasos");
        return "admin/atrasos/lista";
    }
    
    // ── RODAR A VERIFICAÇÃO DE ATRASOS AGORA ──────
    // (a rotina já roda sozinha a cada 15 min; este botão é para não precisar esperar)
    @PostMapping("/processar")
    public String processar(RedirectAttributes redirect) {
        int multas = cobrancaService.processarAtrasos();
        redirect.addFlashAttribute("successMsg", multas == 0
                ? "Verificação concluída: nenhuma multa nova."
                : "Verificação concluída: " + multas + " multa(s) lançada(s).");
        return "redirect:/admin/atrasos";
    }
    
    // ── LANÇAR ACRÉSCIMO ──────────────────────────
    @PostMapping("/{id}/lancar-acrescimo")
    public String lancarAcrescimo(@PathVariable Long id, RedirectAttributes redirect) {
        try {
            pagamentoService.lancarAcrescimo(id);
            redirect.addFlashAttribute("successMsg", "Acréscimo lançado e saldo atualizado!");
        } catch (RuntimeException e) {
            redirect.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/admin/atrasos";
    }
}
