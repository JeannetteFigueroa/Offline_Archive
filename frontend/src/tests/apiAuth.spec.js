import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { api, clearAccessToken, getAccessToken, setAccessToken } from "../services/api";
import authService from "../services/authService";
import adminService from "../services/adminService";
import { getStoredSession } from "../utils/auth";

const responder = (datos, status = 200) => ({
  status,
  ok: status >= 200 && status < 300,
  json: async () => datos
});

let peticion;
beforeEach(() => {
  peticion = vi.fn();
  vi.stubGlobal("fetch", peticion);
});
afterEach(() => {
  vi.unstubAllGlobals();
  clearAccessToken();
  sessionStorage.clear();
  localStorage.clear();
});

describe("Sesión con el backend", () => {
  it("registra el ingreso de stock con una sola solicitud autenticada", async () => {
    setAccessToken("admin");
    peticion.mockResolvedValueOnce(responder({}, 204));

    await expect(adminService.ingresarStock(8, 3)).resolves.toBeNull();

    expect(peticion).toHaveBeenCalledTimes(1);
    expect(peticion.mock.calls[0][0]).toMatch(/\/productos\/8\/stock\?cantidad=3$/);
    expect(peticion.mock.calls[0][1]).toMatchObject({
      method: "POST",
      headers: { Authorization: "Bearer admin" }
    });
  });

  it("renueva un token vencido y reintenta el pedido con el token nuevo", async () => {
    setAccessToken("vencido");
    peticion
      .mockResolvedValueOnce(responder({}, 401))
      .mockResolvedValueOnce(responder({ accessToken: "renovado" }))
      .mockResolvedValueOnce(responder({ numeroPedido: "OFF-000001" }, 201));

    await expect(api.post("/pedidos", { items: [] })).resolves.toEqual({ numeroPedido: "OFF-000001" });
    expect(peticion.mock.calls[1][0]).toMatch(/\/auth\/refresh$/);
    expect(peticion.mock.calls[1][1].credentials).toBe("include");
    expect(peticion.mock.calls[2][1].headers.Authorization).toBe("Bearer renovado");
  });

  it("conserva los errores de registro sin crear una sesión", async () => {
    peticion.mockResolvedValueOnce(responder({ message: "El correo ya se encuentra registrado." }, 409));
    await expect(authService.registro({ email: "cliente@duoc.cl", terms: true }))
      .rejects.toMatchObject({ status: 409 });
    expect(peticion).toHaveBeenCalledTimes(1);
    expect(getStoredSession()).toBeNull();
    expect(getAccessToken()).toBeNull();
  });

  it("envía logout al backend y elimina la sesión y el token locales", async () => {
    peticion
      .mockResolvedValueOnce(responder({
        accessToken: "activo",
        usuario: { correo: "cliente@duoc.cl", nombre: "Cliente", rol: "CLIENTE" }
      }))
      .mockResolvedValueOnce(responder({}, 204));
    await authService.login("cliente@duoc.cl", "clave-de-prueba");
    expect(getStoredSession().email).toBe("cliente@duoc.cl");

    await authService.logout();

    expect(peticion.mock.calls[1][0]).toMatch(/\/auth\/logout$/);
    expect(peticion.mock.calls[1][1].credentials).toBe("include");
    expect(getStoredSession()).toBeNull();
    expect(getAccessToken()).toBeNull();
  });
});