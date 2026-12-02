import { Navigate } from "react-router-dom";
import { useEffect, useState } from "react";
import { getStoredSession } from "../utils/auth";
import authService from "../services/authService";

function AdminRoute({ children }) {
  const session = getStoredSession();
  const [estado, setEstado] = useState("cargando");
  useEffect(() => {
    let activo = true;
    if (!session || session.role !== "admin") {
      setEstado("sin-acceso");
    } else {
      authService.getPerfil().then((perfil) => {
        if (activo) setEstado(perfil.rol === "ADMIN" && perfil.correo?.toLowerCase() === session.email?.toLowerCase() ? "autorizado" : "sin-acceso");
      }).catch((error) => {
        if (activo) setEstado(error.status === 401 || error.status === 403 || !getStoredSession() ? "sin-acceso" : "error");
      });
    }
    return () => { activo = false; };
  }, [session?.email, session?.role]);
  if (estado === "cargando") return <p>Validando sesión...</p>;
  if (estado === "error") return <p role="alert">No se pudo validar la sesión. Inténtalo nuevamente.</p>;
  if (estado !== "autorizado") {
    return <Navigate to="/login" replace state={{ from: "/admin" }} />;
  }
  return children;
}

export default AdminRoute;
