# (OFF)LINE ARCHIVE — E-Commerce Fullstack

Proyecto desarrollado para la asignatura **DSY1104 - Desarrollo Fullstack II (Duoc UC)**.

Tienda online de vestuario y accesorios inspirada en la estética Y2K y la moda alternativa. El proyecto integra un frontend SPA en **React 19 + Vite 8**, una API REST en **Spring Boot 3.3.5 + PostgreSQL**, autenticación mediante **JWT** y documentación interactiva con **Swagger UI**.

---

## 1. REQUISITOS DEL SISTEMA

- **Git:** para descargar el repositorio.
- **Node.js:** se recomienda Node.js 22 LTS (22.12 o posterior dentro de esa rama), junto con npm.
- **Java Development Kit (JDK):** Java 21 LTS, configurado en `JAVA_HOME` y `PATH`.
- **PostgreSQL:** se recomienda la versión 17 (entorno probado: 17.11).
- **Maven:** utilizar el Maven Wrapper incluido en el backend; no es necesario instalar Maven por separado.
- **Navegador web:** Chrome, Edge, Firefox u otro navegador moderno.

Para verificar las herramientas instaladas:

```powershell
node -v
npm -v
java -version
git --version
```

### Descargar el proyecto

```powershell
git clone https://github.com/JeannetteFigueroa/Offline_Archive.git
cd Offline_Archive
git switch main
```

Los comandos de este README están orientados a Windows y PowerShell. Se recomienda abrir dos terminales, una para el backend y otra para el frontend.

---

## 2. ESTRUCTURA DEL PROYECTO

El repositorio está organizado en dos aplicaciones independientes que se comunican mediante HTTP y JSON:

```text
Offline_Archive/
├── frontend/                  # React + Vite + Bootstrap
│   ├── public/                # Recursos estáticos
│   ├── src/
│   │   ├── components/        # Componentes reutilizables y administración
│   │   ├── pages/             # Pantallas de la tienda
│   │   ├── services/          # Comunicación con la API REST
│   │   ├── styles/            # Estilos CSS
│   │   ├── tests/             # Pruebas Vitest
│   │   └── utils/             # Funciones auxiliares
│   ├── .env.example           # Ejemplo de configuración de la API
│   ├── package.json
│   └── vite.config.js
├── backend/                   # Spring Boot + Spring Data JPA
│   ├── src/
│   │   ├── main/java/         # Controladores, servicios, entidades y repositorios
│   │   ├── main/resources/    # application.yml y migraciones Flyway
│   │   └── test/              # Pruebas JUnit 5 y Mockito
│   ├── pom.xml
│   ├── mvnw
│   ├── mvnw.cmd
│   └── .mvn/
├── README.md
└── .gitignore
```

### Funcionalidades principales

- **Cliente:** catálogo, carrito, registro, inicio de sesión, checkout e historial de compras propias.
- **Invitado:** navegación y compras sin cuenta; sus pedidos no se vinculan automáticamente a una cuenta por correo.
- **Administrador:** dashboard, gestión de productos, categorías, inventario y pedidos.
- **Backend:** validación de datos, cálculo de montos, persistencia de pedidos, autenticación JWT y control de acceso.

El carrito utiliza almacenamiento local del navegador. Los pedidos y su historial se consultan desde el backend, no desde órdenes simuladas guardadas localmente.

---

## 3. INSTALACIÓN Y CONFIGURACIÓN DE POSTGRESQL

1. Descarga PostgreSQL desde [postgresql.org](https://www.postgresql.org/download/windows/). Instala el servidor y, opcionalmente, pgAdmin 4 y las herramientas de línea de comandos.
2. Configura una contraseña para el usuario `postgres` y recuerda el puerto de instalación. El puerto habitual es `5432`; en el entorno de pruebas se utilizó `5433`.
3. Desde pgAdmin o SQL Shell (psql), conectado a una base existente como `postgres`, ejecuta una sola vez:

   ```sql
   CREATE DATABASE offline_archive;
   ```

4. Comprueba que PostgreSQL esté en ejecución. Por ejemplo, en PowerShell:

   ```powershell
   Test-NetConnection localhost -Port 5432
   ```

   Si tu instalación utiliza `5433`, reemplaza el puerto en el comando.

No es necesario crear las tablas manualmente. Flyway ejecuta las migraciones al iniciar el backend. El esquema contiene 15 tablas de negocio, además de la tabla de control de migraciones de Flyway.

---

## 4. EJECUCIÓN DEL BACKEND (SPRING BOOT)

Desde la raíz del repositorio, abre una terminal PowerShell:

```powershell
cd backend
$env:DB_HOST="localhost"
$env:DB_PORT="5432"
$env:DB_NAME="offline_archive"
$env:DB_USER="postgres"
$env:DB_PASSWORD="TU_CONTRASENA_POSTGRESQL"
.\mvnw.cmd spring-boot:run
```

Reemplaza `TU_CONTRASENA_POSTGRESQL` por tu contraseña local y ajusta `DB_PORT` si utilizas otro puerto. No subas contraseñas personales al repositorio.

En Linux o macOS se puede usar `./mvnw spring-boot:run` después de configurar las mismas variables mediante `export`.

### Migraciones de base de datos

- `V1__init_schema.sql`: creación del esquema, relaciones y triggers.
- `V2__seed_master_data.sql`: carga de datos iniciales.
- `V3__fix_admin_password.sql`: ajuste de la contraseña inicial del administrador.

### Acceso a la API

| Recurso | URL local |
|---|---|
| API REST v1 | http://localhost:8080/api/v1 |
| Swagger UI | http://localhost:8080/api/swagger-ui.html |
| OpenAPI JSON | http://localhost:8080/api/v3/api-docs |

Al iniciar correctamente el backend, se puede comprobar el catálogo desde otra terminal:

```powershell
Invoke-RestMethod http://localhost:8080/api/v1/productos
```

### Endpoints principales

| Método | Ruta (prefijo `/api/v1`) | Función |
|---|---|---|
| POST | `/auth/registro` | Registrar cliente |
| POST | `/auth/login` | Iniciar sesión |
| POST | `/auth/refresh` | Renovar access token |
| POST | `/auth/logout` | Cerrar sesión en la API |
| GET | `/auth/perfil` | Consultar perfil autenticado |
| GET | `/productos` | Consultar catálogo |
| GET | `/categorias` | Consultar categorías |
| POST | `/pedidos` | Registrar compra con pago simulado |
| GET | `/pedidos/mis-pedidos` | Consultar pedidos propios con autenticación |
| GET | `/pedidos/admin` | Listar pedidos (administrador) |
| PATCH | `/pedidos/admin/{id}/estado` | Actualizar estado (administrador) |
| GET | `/admin/dashboard` | Consultar métricas administrativas |

El catálogo completo de endpoints está disponible en Swagger. Para probar rutas protegidas, inicia sesión, copia el `accessToken` de la respuesta y utiliza la opción **Authorize** de Swagger para enviar el token Bearer.

---

## 5. EJECUCIÓN DEL FRONTEND (REACT + VITE)

Mantén el backend en ejecución. Abre otra terminal desde la raíz del repositorio:

```powershell
cd frontend
npm install
```

Copia la configuración de ejemplo si todavía no tienes un archivo `.env`:

```powershell
if (-not (Test-Path .env)) { Copy-Item .env.example .env }
```

Comprueba que `frontend/.env` contenga:

```env
VITE_API_URL=http://localhost:8080/api/v1
```

Inicia Vite:

```powershell
npm run dev
```

Abre [http://localhost:5173](http://localhost:5173). Si ese puerto está ocupado, libéralo para evitar problemas con los orígenes CORS configurados en el backend.

### Comprobación funcional

1. Registra una cuenta de cliente e inicia sesión.
2. Agrega un producto al carrito y continúa al checkout.
3. Completa los datos de contacto, elige despacho o retiro y un método de pago simulado.
4. Confirma la compra. La API registra el pedido y responde con HTTP `201 Created`; la pantalla muestra un número de pedido como `OFF-000003`.
5. Entra en **Mi Cuenta** y verifica que la compra asociada a tu usuario aparezca en el historial.
6. Inicia sesión como administrador y revisa los pedidos, el inventario y el dashboard.

El backend valida las cantidades y calcula los montos. PostgreSQL genera el número de pedido y descuenta stock al registrar el detalle de la venta; Hibernate recupera el número mediante `@Generated`. Si la creación del pedido falla, el checkout conserva el carrito y muestra el error.

**Importante:** los pagos son simulados. No se realizan cobros reales ni se utiliza una pasarela de pago de producción.

---

## 6. EJECUCIÓN DE PRUEBAS AUTOMATIZADAS

### Frontend (Vitest y React Testing Library)

Desde la raíz del repositorio:

```powershell
cd frontend
npm test
npm run test:coverage
npm run build
```

`npm run test:coverage` utiliza el proveedor V8. Los comandos npm anteriores se ejecutan dentro de `frontend/`, donde está `package.json`.

### Backend (JUnit 5 y Mockito)

Desde otra terminal ubicada en la raíz del repositorio:

```powershell
cd backend
.\mvnw.cmd test
```

### Resultados de las pruebas del 28/11/2026 (antes de fusionar el PR #15)

| Comprobación | Resultado |
|---|---|
| Archivos de pruebas frontend | 11 de 11 aprobados |
| Pruebas frontend | 59 de 59 aprobadas |
| Pruebas backend | 7 de 7 aprobadas |
| Total de pruebas | 66 de 66 aprobadas |
| Compilación frontend | Exitosa |
| Maven test | BUILD SUCCESS |

### Cobertura del frontend (última ejecución registrada)

| Métrica | Cobertura |
|---|---:|
| Sentencias | 45,13 % |
| Condiciones | 35,42 % |
| Funciones | 48,97 % |
| Líneas | 45,93 % |

Se excluyen los estilos CSS de la medición. El porcentaje de pruebas aprobadas no equivale al porcentaje de cobertura de código.

Las verificaciones manuales del 27/11/2026 también comprobaron la creación de pedidos, la respuesta HTTP 201, el historial HTTP 200, la persistencia en PostgreSQL, el descuento de inventario y la visualización de compras en el dashboard.

Como observación de las pruebas, se detectó un pedido sin usuario asociado; no se confirmó si correspondía a una compra de invitado o a una sesión no reconocida. Queda pendiente comprobar la renovación de sesión durante el checkout.

---

## 7. CREDENCIALES DE DEMOSTRACIÓN (DESARROLLO)

| Campo | Valor |
|---|---|
| Correo administrador | `admin@gmail.com` |
| Contraseña de demostración | `Admin123` |
| Rol | `ADMIN` |
| Acceso | http://localhost:5173/login |

Para utilizar una cuenta de cliente, regístrate desde la aplicación. Las contraseñas se almacenan mediante BCrypt. El access token JWT se mantiene en memoria y `sessionStorage`; el refresh token se gestiona mediante una cookie HttpOnly. La configuración establece 15 minutos para el access token y 7 días para el refresh token.

**Uso exclusivamente académico y local:** el inicializador `AdminDataLoader` restablece la contraseña de demostración del administrador en cada arranque. Antes de cualquier despliegue público, se debe modificar ese comportamiento, reemplazar las credenciales predeterminadas, configurar una clave `JWT_SECRET` propia y revisar las reglas de acceso y la exposición de datos en la consulta pública de pedidos. No utilizar la configuración de demostración en producción.

---

## 8. AUTORES Y CURSO

- **Integrantes:** Misael Rojas y Jeannette Figueroa.
- **Asignatura:** DSY1104 - Desarrollo Fullstack II.
- **Sección:** Fullstack-003.
- **Profesor:** Freddy Campos.
- **Institución:** Duoc UC.
- **Evaluación:** Evaluación Parcial N° 3.

La versión integrada en `main` corresponde al [PR #15](https://github.com/JeannetteFigueroa/Offline_Archive/pull/15), que incorpora los cambios del checkout e historial del PR #14.
