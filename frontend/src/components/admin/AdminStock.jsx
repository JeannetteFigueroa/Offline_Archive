/**
 * AdminStock.jsx
 *
 * Pestaña de Ingreso de Stock del panel de administración.
 * Permite seleccionar cualquier producto del catálogo y sumar unidades
 * directamente a su stock actual en PostgreSQL mediante adminService.
 */

import { useState } from "react";
import adminService from "../../services/adminService";

function AdminStock({ productos, setMensaje, recargarProductos }) {
  const [stockId, setStockId] = useState("");
  const [cantidadStock, setCantidadStock] = useState("");

  const actualizarStock = async (e) => {
    e.preventDefault();
    const cantidad = Number(cantidadStock);

    if (!stockId || !Number.isInteger(cantidad) || cantidad <= 0) {
      setMensaje("Selecciona un producto e ingresa una cantidad entera mayor que cero.");
      return;
    }

    const prod = productos.find((p) => String(p.id) === String(stockId) || String(p.backendId) === String(stockId));
    const idBackend = prod?.backendId || (typeof prod?.id === "number" ? prod.id : Number(stockId));

    try {
      if (!prod || !Number.isSafeInteger(idBackend) || idBackend <= 0) {
        throw new Error("Selecciona un producto del inventario.");
      }
      await adminService.ingresarStock(idBackend, cantidad);
      await recargarProductos?.();
    } catch (error) {
      setMensaje(error.message || "No se pudo registrar el ingreso de stock.");
      return;
    }
    setCantidadStock("");
    setMensaje("Ingreso de stock registrado con éxito.");
  };

  return (
    <section className="admin-panel">
      <h2>Ingreso de stock</h2>
      <p className="text-secondary">
        El ingreso se suma al stock disponible del producto seleccionado en PostgreSQL.
      </p>

      <form className="row g-3 align-items-end" onSubmit={actualizarStock}>
        <div className="col-12 col-md-7">
          <label className="form-label">Producto</label>
          <select
            className="form-select"
            value={stockId}
            onChange={(e) => setStockId(e.target.value)}
            required
          >
            <option value="">Selecciona un producto</option>
            {productos.map((producto) => (
              <option key={producto.id} value={producto.id}>
                {producto.nombre} — stock actual: {producto.stock}
              </option>
            ))}
          </select>
        </div>

        <div className="col-12 col-md-3">
          <label className="form-label">Unidades recibidas</label>
          <input
            className="form-control"
            type="number"
            min="1"
            step="1"
            value={cantidadStock}
            onChange={(e) => setCantidadStock(e.target.value)}
            required
          />
        </div>

        <div className="col-12 col-md-2">
          <button className="btn btn-dark w-100" type="submit">
            Ingresar
          </button>
        </div>
      </form>
    </section>
  );
}

export default AdminStock;
