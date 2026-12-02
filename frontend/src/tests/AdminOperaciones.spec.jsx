import { cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";
import AdminCuenta from "../components/admin/AdminCuenta";
import AdminStock from "../components/admin/AdminStock";
import AdminPedidos from "../components/admin/AdminPedidos";
import adminService from "../services/adminService";
import authService from "../services/authService";

vi.mock("../services/adminService", () => ({ default: { ingresarStock: vi.fn() } }));
vi.mock("../services/authService", () => ({ default: { cambiarPassword: vi.fn() } }));

afterEach(() => {
  cleanup();
  vi.resetAllMocks();
});

describe("Operaciones administrativas", () => {
  it("envía el ID interno al rechazar un pedido", () => {
    const cambiarEstado = vi.fn();
    render(<AdminPedidos cambiarEstado={cambiarEstado} ordenes={[{
      backendId: 42,
      numeroPedido: "OFF-000042",
      clienteNombre: "Cliente",
      total: 10000,
      estadoCodigo: "CONFIRMADO"
    }]} />);

    expect(screen.getByText("OFF-000042")).toBeTruthy();
    fireEvent.click(screen.getByRole("button", { name: "Rechazar" }));
    expect(cambiarEstado).toHaveBeenCalledWith(42, "CANCELADO");
  });

  it("conserva el ingreso de stock y muestra el error si la API lo rechaza", async () => {
    adminService.ingresarStock.mockRejectedValue(new Error("Inventario no disponible"));
    const setMensaje = vi.fn();
    const recargarProductos = vi.fn();

    render(<AdminStock productos={[{ id: 5, nombre: "Top", stock: 8 }]}
      setMensaje={setMensaje} recargarProductos={recargarProductos} />);
    fireEvent.change(screen.getByRole("combobox"), { target: { value: "5" } });
    const unidades = screen.getByRole("spinbutton");
    fireEvent.change(unidades, { target: { value: "3" } });
    fireEvent.click(screen.getByRole("button", { name: "Ingresar" }));

    await waitFor(() => expect(setMensaje).toHaveBeenCalledWith("Inventario no disponible"));
    expect(adminService.ingresarStock).toHaveBeenCalledWith(5, 3);
    expect(recargarProductos).not.toHaveBeenCalled();
    expect(unidades.value).toBe("3");
  });

  it("muestra el error de la API al cambiar la contraseña", async () => {
    authService.cambiarPassword.mockRejectedValue(new Error("La contraseña actual no es correcta."));
    render(<AdminCuenta />);

    const input = screen.getByPlaceholderText("Ingresa tu contraseña actual");
    fireEvent.change(input, { target: { value: "actual" } });
    fireEvent.change(screen.getByPlaceholderText("Mínimo 4 caracteres"), { target: { value: "nueva123" } });
    fireEvent.change(screen.getByPlaceholderText("Repite la nueva contraseña"), { target: { value: "nueva123" } });
    fireEvent.submit(input.closest("form"));

    expect(await screen.findByText("La contraseña actual no es correcta.")).toBeTruthy();
    expect(authService.cambiarPassword).toHaveBeenCalledWith({
      passwordActual: "actual",
      nuevaPassword: "nueva123"
    });
  });
});