package br.com.emprestimosmotoristas.service;

import br.com.emprestimosmotoristas.entity.Usuario;
import br.com.emprestimosmotoristas.enums.PerfilUsuario;
import br.com.emprestimosmotoristas.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Cadastro de administradores e troca de senha.
 *
 * Proteções: ninguém desativa o próprio acesso e o sistema nunca fica sem
 * pelo menos um administrador ativo.
 */
@Service
@RequiredArgsConstructor
public class UsuarioAdminService {

    public static final int SENHA_MINIMA_ADMIN = 8;
    private static final Pattern USERNAME_VALIDO = Pattern.compile("^[a-z0-9._-]{3,50}$");

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional(readOnly = true)
    public List<Usuario> listarAdmins() {
        return usuarioRepository.findAllByPerfilOrderByNomeAsc(PerfilUsuario.ADMIN);
    }

    @Transactional
    public Usuario criarAdmin(String nome, String username, String senha, String confirmacao) {
        String nomeLimpo = nome == null ? "" : nome.trim();
        String user = username == null ? "" : username.trim().toLowerCase(Locale.ROOT);

        if (nomeLimpo.length() < 3) {
            throw new RuntimeException("Informe o nome do administrador.");
        }
        if (!USERNAME_VALIDO.matcher(user).matches()) {
            throw new RuntimeException("Usuário inválido: use de 3 a 50 caracteres, só letras minúsculas, números, ponto, hífen ou sublinhado (sem espaço).");
        }
        if (usuarioRepository.existsByUsername(user)) {
            throw new RuntimeException("Já existe um usuário com o login \"" + user + "\".");
        }
        validarNovaSenha(senha, confirmacao, SENHA_MINIMA_ADMIN);

        Usuario admin = Usuario.builder()
                               .nome(nomeLimpo)
                               .username(user)
                               .senha(passwordEncoder.encode(senha))
                               .perfil(PerfilUsuario.ADMIN)
                               .ativo(true)
                               .build();
        return usuarioRepository.save(admin);
    }

    /** Ativa/desativa um administrador. */
    @Transactional
    public Usuario alternarAtivo(Long id, String usernameLogado) {
        Usuario u = buscarAdmin(id);
        if (u.getUsername().equals(usernameLogado)) {
            throw new RuntimeException("Você não pode desativar o seu próprio acesso.");
        }
        if (u.isAtivo() && usuarioRepository.countByPerfilAndAtivoTrue(PerfilUsuario.ADMIN) <= 1) {
            throw new RuntimeException("O sistema precisa ter pelo menos um administrador ativo.");
        }
        u.setAtivo(!u.isAtivo());
        return usuarioRepository.save(u);
    }

    /** O admin define uma nova senha para outro administrador (ex.: esqueceu a senha). */
    @Transactional
    public void redefinirSenhaAdmin(Long id, String novaSenha, String confirmacao) {
        Usuario u = buscarAdmin(id);
        validarNovaSenha(novaSenha, confirmacao, SENHA_MINIMA_ADMIN);
        u.setSenha(passwordEncoder.encode(novaSenha));
        usuarioRepository.save(u);
    }

    /** Qualquer usuário logado (admin ou motorista) troca a própria senha. */
    @Transactional
    public void alterarMinhaSenha(String usernameLogado, String senhaAtual, String novaSenha, String confirmacao) {
        Usuario u = usuarioRepository.findByUsername(usernameLogado)
                                     .orElseThrow(() -> new RuntimeException("Usuário não encontrado."));
        if (senhaAtual == null || !passwordEncoder.matches(senhaAtual, u.getSenha())) {
            throw new RuntimeException("A senha atual está incorreta.");
        }
        int minimo = u.getPerfil() == PerfilUsuario.ADMIN ? SENHA_MINIMA_ADMIN : MotoristaService.SENHA_MINIMA;
        validarNovaSenha(novaSenha, confirmacao, minimo);
        if (passwordEncoder.matches(novaSenha, u.getSenha())) {
            throw new RuntimeException("A nova senha precisa ser diferente da atual.");
        }
        u.setSenha(passwordEncoder.encode(novaSenha));
        usuarioRepository.save(u);
    }

    public int senhaMinima(PerfilUsuario perfil) {
        return perfil == PerfilUsuario.ADMIN ? SENHA_MINIMA_ADMIN : MotoristaService.SENHA_MINIMA;
    }

    private Usuario buscarAdmin(Long id) {
        Usuario u = usuarioRepository.findById(id)
                                     .orElseThrow(() -> new RuntimeException("Usuário não encontrado: " + id));
        if (u.getPerfil() != PerfilUsuario.ADMIN) {
            throw new RuntimeException("Este usuário não é administrador.");
        }
        return u;
    }

    private static void validarNovaSenha(String senha, String confirmacao, int minimo) {
        if (senha == null || senha.length() < minimo) {
            throw new RuntimeException("A senha precisa ter pelo menos " + minimo + " caracteres.");
        }
        if (!senha.equals(confirmacao)) {
            throw new RuntimeException("A confirmação não confere com a senha digitada.");
        }
        if (!senha.equals(senha.trim())) {
            throw new RuntimeException("A senha não pode começar nem terminar com espaço.");
        }
    }
}
