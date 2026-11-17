import { BrowserRouter, Navigate, Route, Routes } from 'react-router'
import { AuthProvider, RutaProtegida } from './auth'
import Layout from './componentes/Layout'
import Login from './paginas/Login'
import Inventario from './paginas/Inventario'

// Las demás pantallas (Articulo, Compras, NuevaCompra, Ventas, NuevaVenta, Venta, Libro)
// se añaden aquí en sus issues, dentro de <Layout />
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
              {/* Cualquier otra ruta: al inventario (y, sin sesión, RutaProtegida lleva a /login) */}
              <Route path="*" element={<Navigate to="/inventario" replace />} />
            </Route>
          </Route>
        </Routes>
      </AuthProvider>
    </BrowserRouter>
  )
}
