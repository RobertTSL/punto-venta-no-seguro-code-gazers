// Prueba de la familia "exposicion de datos sensibles" en el navegador:
//  - la tabla de pagos muestra la tarjeta ENMASCARADA y nunca PAN ni CVV,
//  - la tabla de usuarios no muestra contrasenas,
//  - procesar un pago no imprime los datos de la tarjeta en la consola,
//  - el diagnostico no pide ni guarda secretos de configuracion en el navegador.
import { render, screen, waitFor, cleanup, fireEvent } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

vi.mock('../api/client', () => ({
  default: { get: vi.fn(), post: vi.fn(), put: vi.fn(), delete: vi.fn() },
}))

import cliente from '../api/client'
import Pagos from '../pages/Pagos.jsx'
import Usuarios from '../pages/Usuarios.jsx'
import Diagnostico from '../pages/Diagnostico.jsx'

const montar = (ui) => render(<MemoryRouter>{ui}</MemoryRouter>)

describe('Exposicion de datos sensibles en la interfaz', () => {
  beforeEach(() => {
    cliente.get.mockReset()
    cliente.post.mockReset()
    localStorage.clear()
  })
  afterEach(cleanup)

  it('Pagos: muestra la tarjeta enmascarada y no tiene columna de CVV', async () => {
    cliente.get.mockResolvedValue({
      data: [{ id: 1, ventaId: 1, metodo: 'TARJETA', titular: 'ANA', tarjeta: '**** **** **** 1111', monto: 10, estado: 'APROBADO', referencia: 'TXN-1' }],
    })
    montar(<Pagos />)
    fireEvent.click(screen.getByText('Ver todos'))
    await waitFor(() => expect(screen.getByText('**** **** **** 1111')).toBeTruthy())
    expect(screen.queryByText('CVV', { selector: 'th' })).toBeNull()
    expect(document.body.textContent).not.toContain('4111111111111111')
  })

  it('Pagos: procesar un pago no escribe la tarjeta en la consola', async () => {
    const log = vi.spyOn(console, 'log').mockImplementation(() => {})
    cliente.get.mockResolvedValue({ data: [] })
    cliente.post.mockResolvedValue({ data: { estado: 'APROBADO', referencia: 'TXN-9', tarjeta: '**** **** **** 1111' } })
    montar(<Pagos />)
    fireEvent.change(screen.getByLabelText(/Numero de tarjeta/), { target: { value: '4111111111111111' } })
    fireEvent.click(screen.getByText('Procesar pago'))
    await waitFor(() => expect(cliente.post).toHaveBeenCalled())
    const impreso = JSON.stringify(log.mock.calls)
    expect(impreso).not.toContain('4111111111111111')
    log.mockRestore()
  })

  it('Pagos: el campo CVV es de tipo password (no se ve en pantalla)', () => {
    cliente.get.mockResolvedValue({ data: [] })
    montar(<Pagos />)
    expect(screen.getByLabelText(/CVV/).getAttribute('type')).toBe('password')
  })

  it('Usuarios: no se muestra ninguna contrasena', async () => {
    cliente.get.mockResolvedValue({
      data: [{ id: 1, username: 'admin', nombre: 'Admin', email: 'a@x.com', rol: 'ADMIN', password: 'SECRETO-NO-DEBE-VERSE' }],
    })
    montar(<Usuarios />)
    await waitFor(() => expect(screen.getByText('admin')).toBeTruthy())
    expect(screen.queryByText('Contrasena', { selector: 'th' })).toBeNull()
    expect(document.body.textContent).not.toContain('SECRETO-NO-DEBE-VERSE')
  })

  it('Diagnostico: no pide la configuracion ni guarda secretos en el navegador', async () => {
    cliente.get.mockResolvedValue({ data: { estado: 'ok' } })
    montar(<Diagnostico />)
    await waitFor(() => expect(cliente.get).toHaveBeenCalled())
    const rutas = cliente.get.mock.calls.map((c) => c[0])
    expect(rutas).not.toContain('/configuracion')
    expect(rutas).not.toContain('/pagos/configuracion')
    expect(localStorage.length).toBe(0)
  })
})
