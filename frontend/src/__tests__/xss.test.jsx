// Prueba de la familia XSS: un dato guardado con HTML malicioso NO debe
// convertirse en elementos reales del DOM. Si alguien vuelve a usar
// dangerouslySetInnerHTML, estas pruebas se ponen en rojo.
import { render, screen, waitFor, cleanup } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

const PAYLOAD = '<img src=x onerror="window.__xss=1"><script>window.__xss=1</script>'

vi.mock('../api/client', () => ({
  default: { get: vi.fn(), post: vi.fn(), put: vi.fn(), delete: vi.fn() },
}))
vi.mock('../auth/ContextoAuth.jsx', () => ({
  useAuth: () => ({ usuario: { username: PAYLOAD }, esAdmin: () => false, logout: vi.fn() }),
}))

import cliente from '../api/client'
import Productos from '../pages/Productos.jsx'
import Categorias from '../pages/Categorias.jsx'
import Clientes from '../pages/Clientes.jsx'
import Layout from '../layout/Layout.jsx'

const montar = (ui) => render(<MemoryRouter>{ui}</MemoryRouter>)

function sinInyeccion(contenedor) {
  expect(contenedor.querySelector('img')).toBeNull()
  expect(contenedor.querySelector('script')).toBeNull()
  expect(window.__xss).toBeUndefined()
}

describe('XSS almacenado: la salida se escapa', () => {
  beforeEach(() => {
    delete window.__xss
    cliente.get.mockReset()
  })
  afterEach(cleanup)

  it('Productos: la descripcion se muestra como texto, no como HTML', async () => {
    cliente.get.mockResolvedValue({
      data: [{ id: 1, sku: 'X-1', nombre: 'Prod', descripcion: PAYLOAD, precio: 1, stock: 1 }],
    })
    const { container } = montar(<Productos />)
    await waitFor(() => expect(screen.getByText(PAYLOAD, { exact: false })).toBeTruthy())
    sinInyeccion(container)
  })

  it('Categorias: la descripcion se muestra como texto, no como HTML', async () => {
    cliente.get.mockResolvedValue({ data: [{ id: 1, nombre: 'Cat', descripcion: PAYLOAD }] })
    const { container } = montar(<Categorias />)
    await waitFor(() => expect(screen.getByText(PAYLOAD, { exact: false })).toBeTruthy())
    sinInyeccion(container)
  })

  it('Clientes: el nombre se muestra como texto, no como HTML', async () => {
    cliente.get.mockResolvedValue({ data: [{ id: 1, nombre: PAYLOAD, email: 'a@b.c' }] })
    const { container } = montar(<Clientes />)
    await waitFor(() => expect(screen.getByText(PAYLOAD, { exact: false })).toBeTruthy())
    sinInyeccion(container)
  })

  it('Layout: el username de la cabecera se muestra como texto, no como HTML', () => {
    const { container } = montar(<Layout />)
    expect(screen.getByText(PAYLOAD, { exact: false })).toBeTruthy()
    sinInyeccion(container)
  })
})
