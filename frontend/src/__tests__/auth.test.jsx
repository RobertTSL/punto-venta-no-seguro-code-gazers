// Prueba de la familia Broken Access Control (lado cliente): el rol NUNCA se
// toma de lo que el usuario pueda editar en el navegador (localStorage).
// La autorizacion real se prueba en el backend (SeguridadAccesoTest).
import { render, screen, waitFor, cleanup, act } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

vi.mock('../api/client', () => ({ default: { get: vi.fn(), post: vi.fn() } }))

import cliente from '../api/client'
import { ProveedorAuth, useAuth } from '../auth/ContextoAuth.jsx'

const ADMIN_FALSO = { username: 'vendedor', authorities: [{ authority: 'ROL_ADMIN' }], autoridades: [{ authority: 'ROL_ADMIN' }] }

let ctx
function Sonda() {
  ctx = useAuth()
  return <p data-testid="admin">{String(ctx.esAdmin())}</p>
}

describe('Control de acceso en el cliente', () => {
  beforeEach(() => {
    localStorage.clear()
    cliente.get.mockReset()
    cliente.post.mockReset()
  })
  afterEach(cleanup)

  it('editar el rol en localStorage no da vistas de ADMIN', async () => {
    localStorage.setItem('pv_usuario', JSON.stringify(ADMIN_FALSO))
    cliente.get.mockReturnValue(new Promise(() => {})) // el servidor aun no responde

    render(<ProveedorAuth><Sonda /></ProveedorAuth>)

    // Primer render: antes de que responda el servidor no hay privilegios
    expect(screen.getByTestId('admin').textContent).toBe('false')
  })

  it('el rol de ADMIN solo se reconoce cuando lo confirma el servidor', async () => {
    cliente.get.mockResolvedValue({ data: { username: 'admin', autoridades: [{ authority: 'ROL_ADMIN' }] } })

    render(<ProveedorAuth><Sonda /></ProveedorAuth>)

    await waitFor(() => expect(screen.getByTestId('admin').textContent).toBe('true'))
  })

  it('el login no guarda sesion ni credenciales en localStorage', async () => {
    cliente.get.mockRejectedValueOnce(new Error('401')) // /auth/yo inicial
    render(<ProveedorAuth><Sonda /></ProveedorAuth>)
    await waitFor(() => expect(ctx.cargando).toBe(false))

    cliente.post.mockResolvedValue({ data: { credenciales: 'admin', autoridades: [] } })
    cliente.get.mockResolvedValueOnce({ data: { username: 'admin', autoridades: [{ authority: 'ROL_ADMIN' }] } })
    await act(async () => { await ctx.login('admin', 'secreto') })

    expect(localStorage.getItem('pv_usuario')).toBeNull()
    expect(JSON.stringify({ ...localStorage })).not.toContain('secreto')
  })
})
