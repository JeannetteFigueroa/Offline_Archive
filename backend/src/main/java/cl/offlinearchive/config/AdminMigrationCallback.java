package cl.offlinearchive.config;

import org.flywaydb.core.api.callback.Callback;
import org.flywaydb.core.api.callback.Context;
import org.flywaydb.core.api.callback.Event;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

import java.sql.SQLException;

@Component
public class AdminMigrationCallback implements Callback {
    private final String passwordInicial;
    private boolean administradorNuevo;

    public AdminMigrationCallback(@Value("${ADMIN_INITIAL_PASSWORD:}") String passwordInicial) {
        this.passwordInicial = passwordInicial;
    }

    @Override
    public boolean supports(Event event, Context context) {
        return event == Event.BEFORE_EACH_MIGRATE || event == Event.AFTER_EACH_MIGRATE;
    }

    @Override
    public boolean canHandleInTransaction(Event event, Context context) { return true; }

    @Override
    public void handle(Event event, Context context) {
        String version = context.getMigrationInfo().getVersion().getVersion();
        try {
            if (event == Event.BEFORE_EACH_MIGRATE && version.equals("2")) {
                try (var sentencia = context.getConnection().prepareStatement(
                        "SELECT EXISTS (SELECT 1 FROM usuario WHERE lower(correo) = 'admin@gmail.com')");
                     var resultado = sentencia.executeQuery()) {
                    resultado.next();
                    administradorNuevo = !resultado.getBoolean(1);
                }
                if (administradorNuevo && passwordInicial.isBlank()) {
                    throw new IllegalStateException("Configura ADMIN_INITIAL_PASSWORD para crear el administrador inicial.");
                }
            }
            if (event == Event.AFTER_EACH_MIGRATE && version.equals("2") && administradorNuevo) {
                try (var sentencia = context.getConnection().prepareStatement(
                        "CREATE TABLE admin_inicial_pendiente (password_hash varchar(255) NOT NULL)")) {
                    sentencia.executeUpdate();
                }
                try (var sentencia = context.getConnection().prepareStatement(
                        "INSERT INTO admin_inicial_pendiente (password_hash) VALUES (?)")) {
                    sentencia.setString(1, new BCryptPasswordEncoder().encode(passwordInicial));
                    sentencia.executeUpdate();
                }
            }
            if (event == Event.AFTER_EACH_MIGRATE && version.equals("3")) {
                boolean pendiente;
                try (var sentencia = context.getConnection().prepareStatement("SELECT to_regclass('admin_inicial_pendiente') IS NOT NULL");
                     var resultado = sentencia.executeQuery()) {
                    resultado.next();
                    pendiente = resultado.getBoolean(1);
                }
                if (!pendiente) return;
                try (var sentencia = context.getConnection().prepareStatement(
                        "UPDATE usuario SET password_hash = (SELECT password_hash FROM admin_inicial_pendiente) WHERE lower(correo) = 'admin@gmail.com'")) {
                    sentencia.executeUpdate();
                }
                try (var sentencia = context.getConnection().prepareStatement("DROP TABLE admin_inicial_pendiente")) {
                    sentencia.executeUpdate();
                }
                administradorNuevo = false;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo inicializar el administrador.", e);
        }
    }

    @Override
    public String getCallbackName() { return "administrador-inicial"; }
}
