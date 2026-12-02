import { render, screen } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import { vi } from "vitest";
import AdminRoute from "../components/AdminRoute";
import authService from "../services/authService";
import { SESSION_KEY } from "../utils/auth";

vi.mock("../services/authService", () => ({ default: { getPerfil: vi.fn() } }));

afterEach(() => { localStorage.clear(); vi.resetAllMocks(); });

function mostrarRuta() {
  render(<MemoryRouter initialEntries={["/admin"]}><Routes>
    <Route path="/admin" element={<AdminRoute><p>Información protegida</p></AdminRoute>} />
    <Route path="/login" element={<p>Inicio de sesión</p>} />
  </Routes></MemoryRouter>);
}

it("espera la validación del administrador antes de mostrar el panel", async () => {
  localStorage.setItem(SESSION_KEY, JSON.stringify({ role: "admin", email: "admin@gmail.com" }));
  let resolver;
  authService.getPerfil.mockReturnValue(new Promise((resolve) => { resolver = resolve; }));
  mostrarRuta();
  expect(screen.queryByText("Información protegida")).toBeNull();
  resolver({ rol: "ADMIN", correo: "admin@gmail.com" });
  expect(await screen.findByText("Información protegida")).toBeTruthy();
});

it("no muestra el panel si el perfil del backend no es administrador", async () => {
  localStorage.setItem(SESSION_KEY, JSON.stringify({ role: "admin", email: "admin@gmail.com" }));
  authService.getPerfil.mockResolvedValue({ rol: "CLIENTE", correo: "admin@gmail.com" });
  mostrarRuta();
  expect(await screen.findByText("Inicio de sesión")).toBeTruthy();
  expect(screen.queryByText("Información protegida")).toBeNull();
});
