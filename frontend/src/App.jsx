import { lazy, Suspense } from 'react'
import { BrowserRouter, Navigate, Route, Routes } from 'react-router'
import { AuthProvider, RutaProtegida } from './auth'
import Layout from './componentes/Layout'
import Login from './paginas/Login'
import Inventario from './paginas/Inventario'
import NuevaCompra from './paginas/NuevaCompra'
import Articulo from './paginas/Articulo'
import NuevaVenta from './paginas/NuevaVenta'
import Ventas from './paginas/Ventas'
import Venta from './paginas/Venta'
import Libro from './paginas/Libro'
import Compras from './paginas/Compras'
import Usuarios from './paginas/Usuarios'
import Vendedores from './paginas/Vendedores'
import Vendedor from './paginas/Vendedor'
// La pantalla de estadísticas lleva la librería de gráficas: se descarga solo al abrirla
const Estadisticas = lazy(() => import('./paginas/Estadisticas'))

export default function App() {
  return (
    <BrowserRouter>
      <AuthProvider>
        <Routes>
          <Route path="/login" element={<Login />} />
          <Route element={<RutaProtegida />}>
            <Route element={<Layout />}>
              <Route index element={<Navigate to="/inventario" replace />} />
              <Route path="inventario" element={<Inventario />} />
              <Route path="articulos/:id" element={<Articulo />} />
              <Route path="compras" element={<Compras />} />
              <Route path="compras/nueva" element={<NuevaCompra />} />
              <Route path="ventas" element={<Ventas />} />
              <Route path="ventas/nueva" element={<NuevaVenta />} />
              <Route path="ventas/:id" element={<Venta />} />
              <Route path="libro" element={<Libro />} />
              <Route path="vendedores" element={<Vendedores />} />
              <Route path="vendedores/:id" element={<Vendedor />} />
              <Route path="usuarios" element={<Usuarios />} />
              <Route path="estadisticas" element={
                <Suspense fallback={<div className="text-center py-5"><div className="spinner-border text-secondary" role="status" /></div>}>
                  <Estadisticas />
                </Suspense>} />
              {/* Cualquier otra ruta: al inventario (y, sin sesión, RutaProtegida lleva a /login) */}
              <Route path="*" element={<Navigate to="/inventario" replace />} />
            </Route>
          </Route>
        </Routes>
      </AuthProvider>
    </BrowserRouter>
  )
}
