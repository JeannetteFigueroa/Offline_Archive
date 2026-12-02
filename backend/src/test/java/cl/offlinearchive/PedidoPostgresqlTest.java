package cl.offlinearchive;

import cl.offlinearchive.auth.jwt.JwtService;
import cl.offlinearchive.pedido.dto.CrearPedidoRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import cl.offlinearchive.pedido.dto.ItemPedidoRequest;
import cl.offlinearchive.pedido.service.PedidoService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named = "RUN_POSTGRES_TESTS", matches = "true")
@Transactional
class PedidoPostgresqlTest {

    @DynamicPropertySource
    static void exigirBaseAislada(DynamicPropertyRegistry propiedades) {
        String base = System.getenv("DB_NAME");
        if (base == null || !base.matches("[a-zA-Z0-9_]+_test")) {
            throw new IllegalStateException("Usa una base de pruebas independiente con nombre terminado en _test.");
        }
        propiedades.add("spring.flyway.baseline-on-migrate", () -> false);
    }

    @Autowired JdbcTemplate jdbc;
    @Autowired EntityManager entityManager;
    @Autowired PedidoService pedidos;
    @Autowired MockMvc mvc;
    @Autowired JwtService jwt;
    @Autowired ObjectMapper json;
    @Autowired TestRestTemplate http;
    @Value("${app.jwt.secret}") String secreto;

    @Test
    void permisosAdministrativosEnServidorHttp() {
        String correo = "qa-permisos-" + UUID.randomUUID() + "@duoc.cl";
        String registro = """
                {"nombre":"QA","apellidos":"Permisos","correo":"%s","telefono":"912345678",
                 "password":"ClaveDeIntegracion123","terminosAceptados":true}
                """.formatted(correo);
        HttpHeaders jsonHeaders = new HttpHeaders();
        jsonHeaders.setContentType(MediaType.APPLICATION_JSON);
        var respuesta = http.postForEntity("/v1/auth/registro", new HttpEntity<>(registro, jsonHeaders),
                com.fasterxml.jackson.databind.JsonNode.class);
        assertEquals(201, respuesta.getStatusCode().value());
        String cliente = respuesta.getBody().path("accessToken").asText();
        Long adminId = jdbc.queryForObject("SELECT id FROM usuario WHERE lower(correo) = 'admin@gmail.com'", Long.class);
        String admin = jwt.generateAccessToken("admin@gmail.com", adminId, "ADMIN", "Admin");
        String vencido = new JwtService(secreto, -60000, 60000).generateAccessToken(correo, 1L, "CLIENTE", "QA");
        assertEquals(401, http.getForEntity("/v1/pedidos/admin", String.class).getStatusCode().value());
        for (String token : List.of("invalido", vencido, cliente, admin)) {
            HttpHeaders headers = new HttpHeaders();
            headers.setBearerAuth(token);
            int esperado = token.equals(cliente) ? 403 : token.equals(admin) ? 200 : 401;
            assertEquals(esperado, http.exchange("/v1/pedidos/admin", HttpMethod.GET,
                    new HttpEntity<>(headers), String.class).getStatusCode().value());
        }

        HttpHeaders adminHeaders = new HttpHeaders();
        adminHeaders.setBearerAuth(admin);
        adminHeaders.setContentType(MediaType.APPLICATION_JSON);
        String producto = """
                {"codigo":"QA_%s","categoriaSlug":"tops","nombre":"Producto QA",
                 "precio":10000,"stock":5,"visible":true}
                """.formatted(UUID.randomUUID().toString().substring(0, 8));
        var creado = http.postForEntity("/v1/productos", new HttpEntity<>(producto, adminHeaders),
                com.fasterxml.jackson.databind.JsonNode.class);
        assertEquals(201, creado.getStatusCode().value());
        Long productoId = creado.getBody().path("id").asLong();
        String pedido = """
                {"clienteNombre":"Cliente QA","clienteCorreo":"%s","clienteTelefono":"912345678",
                 "regionNombre":"Metropolitana de Santiago","comunaNombre":"Santiago",
                 "direccionEntrega":"Direccion QA","tipoEntregaCodigo":"DOMICILIO",
                 "metodoPagoCodigo":"DEBITO","items":[{"productoId":%d,"cantidad":1}]}
                """.formatted(correo, productoId);
        var invitado = http.postForEntity("/v1/pedidos", new HttpEntity<>(pedido, jsonHeaders),
                com.fasterxml.jackson.databind.JsonNode.class);
        assertEquals(201, invitado.getStatusCode().value());
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM pedido WHERE id = ? AND usuario_id IS NULL",
                Integer.class, invitado.getBody().path("id").asLong()));
        for (String token : List.of("invalido", vencido)) {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBearerAuth(token);
            assertEquals(401, http.postForEntity("/v1/pedidos", new HttpEntity<>(pedido, headers),
                    String.class).getStatusCode().value());
        }
    }

    @Test
    void checkoutInvitadoYCredencialesInvalidas() throws Exception {
        Long producto = crearProducto();
        String correo = "cliente-" + UUID.randomUUID() + "@duoc.cl";
        String registro = """
                {"nombre":"Cliente","apellidos":"Prueba","correo":"%s","telefono":"912345678",
                 "password":"ClaveDeIntegracion123","terminosAceptados":true}
                """.formatted(correo);
        String usuario = mvc.perform(post("/api/v1/auth/registro").contextPath("/api")
                        .contentType(MediaType.APPLICATION_JSON).content(registro))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String token = json.readTree(usuario).path("accessToken").asText();
        String solicitud = json.writeValueAsString(solicitudCompra(producto, correo));
        String expirado = new JwtService(secreto, -60000, 60000)
                .generateAccessToken(correo, 1L, "CLIENTE", "Cliente");

        for (String credencial : List.of("Bearer invalido", "Bearer " + expirado, "Basic invalido")) {
            mvc.perform(post("/api/v1/pedidos").contextPath("/api")
                            .header("Authorization", credencial)
                            .contentType(MediaType.APPLICATION_JSON).content(solicitud))
                    .andExpect(status().isUnauthorized());
        }
        String invitado = mvc.perform(post("/api/v1/pedidos").contextPath("/api")
                        .contentType(MediaType.APPLICATION_JSON).content(solicitud))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        Long idInvitado = json.readTree(invitado).path("id").asLong();
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM pedido WHERE id = ? AND usuario_id IS NULL",
                Integer.class, idInvitado));
        mvc.perform(get("/api/v1/pedidos/" + json.readTree(invitado).path("numeroPedido").asText())
                        .contextPath("/api").header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
        String autenticado = mvc.perform(post("/api/v1/pedidos").contextPath("/api")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(solicitud))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        assertEquals(correo, jdbc.queryForObject("SELECT u.correo FROM pedido p JOIN usuario u ON u.id = p.usuario_id WHERE p.id = ?",
                String.class, json.readTree(autenticado).path("id").asLong()));
    }

    @Test
    void validaPerfilYPermisosAdministrativos() throws Exception {
        String correo = "cliente-" + UUID.randomUUID() + "@duoc.cl";
        String registro = """
                {"nombre":"Cliente","apellidos":"Prueba","correo":"%s","telefono":"912345678",
                 "password":"ClaveDeIntegracion123","terminosAceptados":true,"region":"Metropolitana de Santiago",
                 "comuna":"Santiago","direccion":"Calle de integración 123"}
                """.formatted(correo);

        String cuerpo = mvc.perform(post("/api/v1/auth/registro").contextPath("/api")
                        .contentType(MediaType.APPLICATION_JSON).content(registro))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.usuario.direccion").value("Calle de integración 123"))
                .andReturn().getResponse().getContentAsString();
        String cliente = json.readTree(cuerpo).path("accessToken").asText();

        mvc.perform(get("/api/v1/auth/perfil").contextPath("/api").header("Authorization", "Bearer " + cliente))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.comuna").value("Santiago"));

        Long adminId = jdbc.queryForObject("SELECT id FROM usuario WHERE lower(correo) = 'admin@gmail.com'", Long.class);
        String admin = jwt.generateAccessToken("admin@gmail.com", adminId, "ADMIN", "Admin");

        for (String ruta : List.of("/v1/productos/admin", "/v1/pedidos/admin", "/v1/admin/dashboard")) {
            mvc.perform(get("/api" + ruta).contextPath("/api")).andExpect(status().isUnauthorized());
            mvc.perform(get("/api" + ruta).contextPath("/api").header("Authorization", "Bearer invalido"))
                    .andExpect(status().isUnauthorized());
            mvc.perform(get("/api" + ruta).contextPath("/api").header("Authorization", "Bearer " + cliente))
                    .andExpect(status().isForbidden());
            mvc.perform(get("/api" + ruta).contextPath("/api").header("Authorization", "Bearer " + admin))
                    .andExpect(status().isOk());
        }

        Long producto = crearProducto();
        String compra = mvc.perform(post("/api/v1/pedidos").contextPath("/api")
                        .header("Authorization", "Bearer " + cliente)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(solicitudCompra(producto, correo))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(13990))
                .andReturn().getResponse().getContentAsString();
        String numeroPedido = json.readTree(compra).path("numeroPedido").asText();
        String rutaPedido = "/api/v1/pedidos/" + numeroPedido;
        mvc.perform(get(rutaPedido).contextPath("/api").header("Authorization", "Bearer " + cliente))
                .andExpect(status().isOk()).andExpect(jsonPath("$.clienteCorreo").value(correo));
        mvc.perform(get(rutaPedido).contextPath("/api").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/pedidos/mis-pedidos").contextPath("/api")
                        .header("Authorization", "Bearer " + cliente))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].numeroPedido").value(numeroPedido));

        String otroCorreo = "otro-" + UUID.randomUUID() + "@duoc.cl";
        String otroUsuarioCuerpo = mvc.perform(post("/api/v1/auth/registro").contextPath("/api")
                        .contentType(MediaType.APPLICATION_JSON).content(registro.replace(correo, otroCorreo)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String otroCliente = json.readTree(otroUsuarioCuerpo).path("accessToken").asText();
        mvc.perform(get(rutaPedido).contextPath("/api").header("Authorization", "Bearer " + otroCliente))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.clienteCorreo").doesNotExist());

        mvc.perform(get(rutaPedido).contextPath("/api"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v3/api-docs").contextPath("/api"))
                .andExpect(status().isOk());
    }

    @Test
    void compraYCancelaConUnSoloMovimientoPorOperacion() {
        Long producto = crearProducto();
        CrearPedidoRequest pedido = solicitudCompra(producto, "prueba@duoc.cl");

        var compra = pedidos.crearPedido(pedido, null);
        entityManager.flush();

        assertTrue(compra.getNumeroPedido().matches("OFF-[0-9]{6,}"));
        assertEquals(13990, compra.getTotal());
        assertEquals(7, stock(producto));

        pedidos.actualizarEstadoPedido(compra.getId(), "CANCELADO");
        entityManager.flush();
        assertEquals(8, stock(producto));

        pedidos.actualizarEstadoPedido(compra.getId(), "CANCELADO");
        entityManager.flush();
        assertEquals(8, stock(producto));
        assertEquals(List.of("VENTA:-1", "CANCELACION:1"), jdbc.queryForList("""
                SELECT tipo || ':' || cantidad FROM movimiento_stock WHERE pedido_id = ? ORDER BY id
                """, String.class, compra.getId()));
    }

    private Long crearProducto() {
        String codigo = "TEST_" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        return jdbc.queryForObject("""
                INSERT INTO producto (codigo, categoria_id, nombre, precio, stock, visible)
                SELECT ?, id, 'Producto para prueba', 10000, 8, true FROM categoria WHERE slug = 'tops'
                RETURNING id
                """, Long.class, codigo);
    }

    private CrearPedidoRequest solicitudCompra(Long producto, String correo) {
        ItemPedidoRequest item = new ItemPedidoRequest();
        item.setProductoId(producto);
        item.setCantidad(1);
        CrearPedidoRequest pedido = new CrearPedidoRequest();
        pedido.setClienteNombre("Cliente de prueba");
        pedido.setClienteCorreo(correo);
        pedido.setClienteTelefono("912345678");
        pedido.setRegionNombre("Metropolitana de Santiago");
        pedido.setComunaNombre("Santiago");
        pedido.setDireccionEntrega("Dirección de prueba 100");
        pedido.setTipoEntregaCodigo("DOMICILIO");
        pedido.setMetodoPagoCodigo("DEBITO");
        pedido.setItems(List.of(item));
        return pedido;
    }

    private Integer stock(Long producto) {
        return jdbc.queryForObject("SELECT stock FROM producto WHERE id = ?", Integer.class, producto);
    }
}
