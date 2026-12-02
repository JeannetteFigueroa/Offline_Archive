package cl.offlinearchive;

import cl.offlinearchive.auth.jwt.JwtAuthenticationFilter;
import cl.offlinearchive.auth.jwt.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class OfflineArchiveApplicationTests {

    @Test
    void checkoutRechazaUnTokenVencidoAntesDeProcesarComoInvitado() throws Exception {
        JwtService jwt = new JwtService("clave-de-prueba-para-firmas-de-jwt", -60_000, 60_000);
        JwtAuthenticationFilter filtro = new JwtAuthenticationFilter(jwt, null);
        MockHttpServletRequest solicitud = new MockHttpServletRequest("POST", "/api/v1/pedidos");
        solicitud.setContextPath("/api");
        solicitud.setServletPath("/v1/pedidos");
        solicitud.addHeader("Authorization", "Bearer " + jwt.generateAccessToken("cliente@duoc.cl", 1L, "CLIENTE", "Cliente"));
        MockHttpServletResponse respuesta = new MockHttpServletResponse();
        MockFilterChain cadena = new MockFilterChain();

        filtro.doFilter(solicitud, respuesta, cadena);

        assertEquals(401, respuesta.getStatus());
        assertNull(cadena.getRequest());
    }
}