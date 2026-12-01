package cl.offlinearchive.config;

import cl.offlinearchive.usuario.entity.Usuario;
import cl.offlinearchive.usuario.repository.UsuarioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class AdminDataLoader {

    private static final Logger log = LoggerFactory.getLogger(AdminDataLoader.class);

    @Bean
    public CommandLineRunner initAdminUser(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder,
            @Value("${ADMIN_INITIAL_PASSWORD:}") String passwordInicial) {
        return args -> {
            String adminEmail = "admin@gmail.com";
            if (usuarioRepository.findByCorreoIgnoreCase(adminEmail).isPresent() || passwordInicial.isBlank()) {
                return;
            }

            Usuario admin = new Usuario();
            admin.setNombre("Admin");
            admin.setApellidos("Offline");
            admin.setCorreo(adminEmail);
            admin.setTelefono("912345678");
            admin.setRol("ADMIN");
            admin.setActivo(true);
            admin.setPasswordHash(passwordEncoder.encode(passwordInicial));
            usuarioRepository.save(admin);
            log.info("Usuario administrador inicializado: {}", adminEmail);
        };
    }
}
