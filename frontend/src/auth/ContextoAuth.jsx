import { createContext, useContext, useEffect, useState } from 'react'
import cliente from '../api/client'

const ContextoAuth = createContext(null)

// El usuario y su rol viven SOLO en memoria y siempre vienen del servidor
// (GET /auth/yo). Nada de esto se guarda en localStorage: editarlo desde
// DevTools ya no cambia lo que se muestra. La autorizacion real la hace la API.
export function ProveedorAuth({ children }) {
  const [usuario, setUsuario] = useState(null)
  const [cargando, setCargando] = useState(true)

  useEffect(() => {
    // Limpia restos de versiones anteriores que guardaban sesion, credenciales y secretos
    // de configuracion en el navegador (localStorage, IndexedDB y cookie legible por JS)
    try {
      localStorage.removeItem('pv_usuario')
      localStorage.removeItem('pv_cfg')
      document.cookie = 'pv_mail=; Max-Age=0; path=/'
      indexedDB.deleteDatabase('pv_cache')
    } catch {
      /* sin acceso a storage */
    }
    cliente
      .get('/auth/yo')
      .then((r) => setUsuario(r.data))
      .catch(() => setUsuario(null))
      .finally(() => setCargando(false))
  }, [])

  const login = async (username, password) => {
    await cliente.post('/auth/login', { username, password })
    // Se consulta la identidad real al servidor en vez de confiar en la respuesta del login
    const { data } = await cliente.get('/auth/yo')
    setUsuario(data)
    return data
  }

  const logout = async () => {
    try {
      await cliente.post('/auth/logout')
    } finally {
      setUsuario(null)
    }
  }

  const esAdmin = () => (usuario?.autoridades ?? []).some((a) => a.authority === 'ROL_ADMIN')

  return (
    <ContextoAuth.Provider value={{ usuario, cargando, login, logout, esAdmin }}>
      {children}
    </ContextoAuth.Provider>
  )
}

export function useAuth() {
  return useContext(ContextoAuth)
}