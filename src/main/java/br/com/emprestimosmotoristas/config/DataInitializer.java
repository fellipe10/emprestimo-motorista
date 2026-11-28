package br.com.emprestimosmotoristas.config;

import br.com.emprestimosmotoristas.entity.Usuario;
import br.com.emprestimosmotoristas.enums.PerfilUsuario;
import br.com.emprestimosmotoristas.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Cria o usuário administrador no primeiro start.
 * Login e senha vêm das variáveis de ambiente ADMIN_USERNAME / ADMIN_PASSWORD
 * (padrão: admin / admin123 — troque em produção).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {
    
    private static final String SENHA_PADRAO = "admin123";
    
    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    
    @Value("${app.admin.username:admin}")
    private String adminUsername;
    
    @Value("${app.admin.password:" + SENHA_PADRAO + "}")
    private String adminPassword;
    
    @Override
    public void run(String... args) {
        if (usuarioRepository.existsByUsername(adminUsername)) {
            return;
        }
        
        Usuario admin = Usuario.builder()
                               .username(adminUsername)
                               .senha(passwordEncoder.encode(adminPassword))
                               .nome("Administrador")
                               .perfil(PerfilUsuario.ADMIN)
                               .ativo(true)
                               .build();
        usuarioRepository.save(admin);
        
        log.info("Usuário administrador '{}' criado.", adminUsername);
        if (SENHA_PADRAO.equals(adminPassword)) {
            log.warn("ATENÇÃO: o admin foi criado com a senha padrão. Defina ADMIN_PASSWORD antes de ir para produção.");
        }
    }
}
