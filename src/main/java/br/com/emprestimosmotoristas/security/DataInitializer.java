package br.com.emprestimosmotoristas.config;

import br.com.emprestimosmotoristas.entity.Usuario;
import br.com.emprestimosmotoristas.enums.PerfilUsuario;
import br.com.emprestimosmotoristas.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {
    
    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    
    @Override
    public void run(String... args) {
        if (!usuarioRepository.existsByUsername("admin")) {
            Usuario admin = Usuario.builder()
                                   .username("admin")
                                   .senha(passwordEncoder.encode("admin123"))
                                   .nome("Administrador")
                                   .perfil(PerfilUsuario.ADMIN)
                                   .ativo(true)
                                   .build();
            
            usuarioRepository.save(admin);
            log.info("==============================================");
            log.info("  Usuário admin criado com sucesso!");
            log.info("  Login: admin");
            log.info("  Senha: admin123");
            log.info("  ** Troque a senha após o primeiro acesso **");
            log.info("==============================================");
        }
    }
}