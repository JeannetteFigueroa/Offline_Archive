import { useEffect, useState } from "react";
import { api } from "../services/api";

export default function useUbicaciones() {
  const [regiones, setRegiones] = useState({});
  const [error, setError] = useState("");

  useEffect(() => {
    let activo = true;
    api.get("/ubicaciones/regiones").then((datos) => {
      if (activo) setRegiones(Object.fromEntries(datos.map((region) => [region.nombre, region.comunas])));
    }).catch(() => {
      if (activo) setError("No se pudieron cargar las regiones y comunas. Inténtalo nuevamente.");
    });
    return () => { activo = false; };
  }, []);

  return { regiones, error };
}
