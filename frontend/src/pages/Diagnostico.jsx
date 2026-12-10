import { useEffect, useState } from 'react'
import cliente from '../api/client'

// Los secretos de configuracion NUNCA se piden ni se guardan en el navegador
// (antes se copiaban a localStorage, IndexedDB y cookies). La pantalla solo muestra el estado.
export default function Diagnostico() {
  const [salud, setSalud] = useState(null)

  useEffect(() => {
    cliente.get('/salud').then((r) => setSalud(r.data)).catch(() => {})
  }, [])

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 16 }}>
      <h1>Diagnostico del sistema</h1>

      <section>
        <h2>Estado del servicio</h2>
        {salud && <pre>{JSON.stringify(salud, null, 2)}</pre>}
      </section>

      <section>
        <h2>Spring Boot Actuator</h2>
        {/* Solo se publica /actuator/health: env, configprops y heapdump ya no existen */}
        <p>
          <a href="/actuator/health" target="_blank" rel="noreferrer">
            /actuator/health
          </a>
        </p>
      </section>
    </div>
  )
}
