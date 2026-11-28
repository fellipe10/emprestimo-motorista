package br.com.emprestimosmotoristas.controller;

import br.com.emprestimosmotoristas.entity.Emprestimo;
import br.com.emprestimosmotoristas.entity.Parcela;
import br.com.emprestimosmotoristas.enums.StatusEmprestimo;
import br.com.emprestimosmotoristas.repository.FichaAdesaoRepository;
import br.com.emprestimosmotoristas.service.CobrancaService;
import br.com.emprestimosmotoristas.service.EmprestimoService;
import br.com.emprestimosmotoristas.service.MotoristaService;
import br.com.emprestimosmotoristas.service.PagamentoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
@RequestMapping({"/admin/emprestimo", "/admin/emprestimos"})
@RequiredArgsConstructor
public class EmprestimoController {

    private final EmprestimoService emprestimoService;
    private final MotoristaService motoristaService;
    private final PagamentoService pagamentoService;
    private final CobrancaService cobrancaService;
    private final FichaAdesaoRepository fichaAdesaoRepository;

    @GetMapping
    public String listar(
            @RequestParam(required = false) Long motoristaId,
            @RequestParam(required = false) StatusEmprestimo status,
            Model model
                        ) {
        List<Emprestimo> emprestimos = motoristaId != null
                                       ? emprestimoService.listarPorMotorista(motoristaId)
                                       : status != null
                                         ? emprestimoService.listarPorStatus(status)
                                         : emprestimoService.listarTodos();
        if (motoristaId != null && status != null) {
            emprestimos = emprestimos.stream().filter(e -> e.getStatus() == status).toList();
        }

        model.addAttribute("emprestimos", emprestimos);
        model.addAttribute("motoristas", motoristaService.listarTodos());
        model.addAttribute("statusList", StatusEmprestimo.values());
        model.addAttribute("statusFiltro", status);
        model.addAttribute("motoristaFiltro", motoristaId);
        model.addAttribute("pageTitle", "Empréstimos");
        model.addAttribute("paginaAtiva", "emprestimos");

        return "admin/emprestimo/lista";
    }

    @GetMapping("/novo")
    public String formNovo(
            @RequestParam(required = false) Long motoristaId,
            Model model
                          ) {
        prepararForm(model, emprestimoService.novoComPadroes(), motoristaId);
        return "admin/emprestimo/form";
    }

    @PostMapping("/novo")
    public String salvar(
            @Valid @ModelAttribute("emprestimo") Emprestimo emprestimo,
            BindingResult result,
            @RequestParam(required = false) Long motoristaId,
            Model model,
            RedirectAttributes redirect
                        ) {
        if (motoristaId == null) {
            model.addAttribute("errorMsg", "Selecione o motorista.");
            prepararForm(model, emprestimo, null);
            return "admin/emprestimo/form";
        }
        if (result.hasErrors()) {
            prepararForm(model, emprestimo, motoristaId);
            return "admin/emprestimo/form";
        }

        try {
            Emprestimo criado = emprestimoService.criar(emprestimo, motoristaId);
            redirect.addFlashAttribute("successMsg", "Empréstimo criado com " + criado.getQuantidadeParcelas() + " parcelas!");
            return "redirect:/admin/emprestimos/" + criado.getId();
        } catch (RuntimeException e) {
            model.addAttribute("errorMsg", e.getMessage());
            prepararForm(model, emprestimo, motoristaId);
            return "admin/emprestimo/form";
        }
    }

    @GetMapping("/{id}")
    public String detalhe(@PathVariable Long id, Model model) {
        Emprestimo e = emprestimoService.buscarPorId(id);
        List<Parcela> parcelas = cobrancaService.listarParcelas(id);

        model.addAttribute("emprestimo", e);
        model.addAttribute("parcelas", parcelas);
        model.addAttribute("parcelasPagas", parcelas.stream().filter(Parcela::isPaga).count());
        model.addAttribute("pagamentos", pagamentoService.listarPorEmprestimo(id));
        model.addAttribute("percentualPago", emprestimoService.percentualPago(e));
        model.addAttribute("totalPago", cobrancaService.totalPago(id));
        model.addAttribute("totalPendente", cobrancaService.totalPendente(id));
        model.addAttribute("totalMultas", cobrancaService.totalMultas(id));
        fichaAdesaoRepository.findByEmprestimoId(id).ifPresent(f -> model.addAttribute("ficha", f));
        model.addAttribute("pageTitle", "Empréstimo #" + id);
        model.addAttribute("paginaAtiva", "emprestimos");

        return "admin/emprestimo/detalhe";
    }

    @PostMapping("/{id}/cancelar")
    public String cancelar(@PathVariable Long id, RedirectAttributes redirect) {
        try {
            emprestimoService.cancelar(id);
            redirect.addFlashAttribute("successMsg", "Empréstimo cancelado (pagamentos pendentes e parcelas em aberto também foram cancelados).");
        } catch (RuntimeException e) {
            redirect.addFlashAttribute("errorMsg", e.getMessage());
        }

        return "redirect:/admin/emprestimos/" + id;
    }

    private void prepararForm(Model model, Emprestimo emprestimo, Long motoristaId) {
        model.addAttribute("emprestimo", emprestimo);
        model.addAttribute("motoristas", motoristaService.listarAtivos());
        model.addAttribute("motoristaPreSelecionado", motoristaId);
        model.addAttribute("pageTitle", "Novo Empréstimo");
        model.addAttribute("paginaAtiva", "emprestimos");
    }
}
