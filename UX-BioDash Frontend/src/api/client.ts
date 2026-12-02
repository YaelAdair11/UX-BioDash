import axios, { AxiosError } from 'axios'
import type { ErrorApi } from './types'

/**
 * Cliente HTTP único para hablar con el backend REST.
 * En desarrollo las rutas /api se reenvían al backend mediante el proxy de Vite.
 * En producción se puede definir VITE_API_URL con la URL absoluta del backend.
 */
export const http = axios.create({
  baseURL: import.meta.env.VITE_API_URL ?? '/api',
  timeout: 60_000,
})

export const USE_MOCK = (import.meta.env.VITE_USE_MOCK ?? 'true') !== 'false'

const SIN_CONEXION = 'No se pudo conectar con el servidor de UX-BioDash. Verifica que el backend esté en ejecución.'

/**
 * 502, 503 y 504 sin cuerpo propio los genera un intermediario (el proxy de Vite, un servidor web o la
 * app de escritorio) cuando el backend no responde: para el evaluador es lo mismo que no tener conexión.
 */
const CODIGOS_SIN_BACKEND = new Set([502, 503, 504])

/** Convierte cualquier error de red/servidor en un mensaje claro para el evaluador. */
export function toErrorApi(err: unknown): ErrorApi {
  if (err instanceof AxiosError) {
    const data = err.response?.data as Partial<ErrorApi> | undefined
    if (err.response) {
      const status = err.response.status
      return {
        status,
        mensaje: data?.mensaje ?? (CODIGOS_SIN_BACKEND.has(status) ? SIN_CONEXION : `El servidor respondió con el código ${status}.`),
        detalles: data?.detalles,
      }
    }
    return { status: 0, mensaje: SIN_CONEXION }
  }
  if (err && typeof err === 'object' && 'mensaje' in err) return err as ErrorApi
  return { status: 0, mensaje: err instanceof Error ? err.message : 'Error desconocido.' }
}
