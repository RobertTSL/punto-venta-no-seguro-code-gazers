import axios from 'axios'

// La sesion viaja SOLO en la cookie PVSESSION (HttpOnly + Secure + SameSite=Strict): este codigo
// nunca la lee ni la guarda; withCredentials hace que el navegador la adjunte en el mismo origen.
const cliente = axios.create({
  baseURL: '/api',
  withCredentials: true,
  timeout: 15000,
})

// Las peticiones y respuestas NO se vuelcan a la consola: llevan contrasenas y datos de tarjeta.
// Ante un error solo se registra el metodo, la ruta y el codigo de estado.
cliente.interceptors.response.use(
  (respuesta) => respuesta,
  (error) => {
    console.error('[Error]', error.config?.method?.toUpperCase(), error.config?.url, error.response?.status)
    return Promise.reject(error)
  },
)

export default cliente