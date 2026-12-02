import { beforeEach, describe, expect, it, vi } from "vitest";
import { api } from "../services/api";
import pedidoService from "../services/pedidoService";

vi.mock("../services/api", () => ({ api: { post: vi.fn() } }));

describe("pedidoService", () => {
  const orden = {
    nombre: "Cliente",
    correo: "cliente@duoc.cl",
    telefono: "912345678",
    comuna: "Santiago",
    direccion: "Calle 123",
    tipoEntrega: "domicilio",
    metodoPago: "débito",
    carrito: [{ id: 5, cantidad: 2 }]
  };

  beforeEach(() => vi.clearAllMocks());

  it("envía el código de pago y el ID numérico del producto", async () => {
    const pedido = { numeroPedido: "OFF-000001", total: 12000 };
    api.post.mockResolvedValue(pedido);

    await expect(pedidoService.crearPedido(orden)).resolves.toEqual(pedido);
    expect(api.post).toHaveBeenCalledWith("/pedidos", expect.objectContaining({
      metodoPagoCodigo: "DEBITO",
      items: [{ productoId: 5, cantidad: 2 }]
    }));
  });

  it("rechaza un carrito antiguo con un código comercial como ID", async () => {
    await expect(pedidoService.crearPedido({
      ...orden,
      carrito: [{ id: "OFF-TOP-05", cantidad: 1 }]
    })).rejects.toThrow("productos inválidos");
    expect(api.post).not.toHaveBeenCalled();
  });
});