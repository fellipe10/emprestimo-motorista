package br.com.emprestimosmotoristas.service;

import br.com.emprestimosmotoristas.entity.Endereco;
import br.com.emprestimosmotoristas.entity.Motorista;
import br.com.emprestimosmotoristas.entity.Usuario;
import br.com.emprestimosmotoristas.enums.PerfilUsuario;
import br.com.emprestimosmotoristas.repository.MotoristaRepository;
import br.com.emprestimosmotoristas.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class MotoristaService {

    public static final int SENHA_MINIMA = 6;

    private final MotoristaRepository motoristaRepository;
    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;

    public List<Motorista> listarTodos() {
        return motoristaRepository.findAll();
    }

    public List<Motorista> listarAtivos() {
        return motoristaRepository.findAllByAtivoTrue();
    }

    public Motorista buscarPorId(Long id) {
        return motoristaRepository.findById(id)
                                  .orElseThrow(() -> new RuntimeException("Motorista não encontrado: " + id));
    }

    @Transactional
    public Motorista salvar(Motorista motorista, String senhaAcesso) {
        // Valida CPF duplicado em novo cadastro
        if (motorista.getId() == null && motoristaRepository.existsByCpf(motorista.getCpf())) {
            throw new RuntimeException("CPF já cadastrado: " + motorista.getCpf());
        }

        // Cria usuário de acesso para o motorista (apenas no cadastro)
        if (motorista.getId() == null) {
            if (senhaAcesso == null || senhaAcesso.trim().length() < SENHA_MINIMA) {
                throw new RuntimeException("A senha de acesso precisa ter pelo menos " + SENHA_MINIMA + " caracteres.");
            }

            String username = gerarUsername(motorista.getCpf());

            Usuario usuario = Usuario.builder()
                                     .username(username)
                                     .senha(passwordEncoder.encode(senhaAcesso.trim()))
                                     .nome(motorista.getNome())
                                     .perfil(PerfilUsuario.MOTORISTA)
                                     .ativo(true)
                                     .build();

            usuarioRepository.save(usuario);
            motorista.setUsuario(usuario);
            motorista.setAtivo(true);
        }

        return motoristaRepository.save(motorista);
    }

    @Transactional
    public Motorista atualizar(Long id, Motorista dadosNovos) {
        Motorista existente = buscarPorId(id);

        existente.setNome(dadosNovos.getNome());
        existente.setRgCnh(dadosNovos.getRgCnh());
        existente.setTelefone(dadosNovos.getTelefone());
        existente.setPlacaVeiculo(dadosNovos.getPlacaVeiculo());
        existente.setModeloAnoVeiculo(dadosNovos.getModeloAnoVeiculo());
        existente.setChavePix(dadosNovos.getChavePix());

        // Endereço agora também é atualizado (antes era ignorado na edição)
        Endereco novo = dadosNovos.getEndereco();
        if (novo != null) {
            Endereco end = existente.getEndereco() != null ? existente.getEndereco() : new Endereco();
            end.setCep(novo.getCep());
            end.setLogradouro(novo.getLogradouro());
            end.setNumero(novo.getNumero());
            end.setComplemento(novo.getComplemento());
            end.setBairro(novo.getBairro());
            end.setCidade(novo.getCidade());
            end.setEstado(novo.getEstado());
            existente.setEndereco(end);
        }

        // Atualiza nome do usuário vinculado
        if (existente.getUsuario() != null) {
            existente.getUsuario().setNome(dadosNovos.getNome());
            usuarioRepository.save(existente.getUsuario());
        }

        return motoristaRepository.save(existente);
    }

    @Transactional
    public void alternarAtivo(Long id) {
        Motorista motorista = buscarPorId(id);
        motorista.setAtivo(!motorista.isAtivo());

        // Sincroniza com o usuário vinculado
        if (motorista.getUsuario() != null) {
            motorista.getUsuario().setAtivo(motorista.isAtivo());
            usuarioRepository.save(motorista.getUsuario());
        }

        motoristaRepository.save(motorista);
    }

    // Gera username a partir do CPF (apenas números)
    private String gerarUsername(String cpf) {
        String base = cpf.replaceAll("[^0-9]", "");
        // Garante que não haja username duplicado
        String username = base;
        int contador = 1;
        while (usuarioRepository.existsByUsername(username)) {
            username = base + contador++;
        }
        return username;
    }
}
