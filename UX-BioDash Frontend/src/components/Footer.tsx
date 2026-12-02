import { useEffect, useState } from 'react'
import { http, USE_MOCK } from '../api/client'

type Conexion = 'comprobando' | 'conectada' | 'sin-conexion'

/** Cada cuánto se vuelve a comprobar que el backend responde. */
const INTERVALO_MS = 15_000

/**
 * Comprueba de verdad que la API responde (no basta con no estar en modo simulado):
 * al montar, cada INTERVALO_MS y al volver a la ventana.
 */
function useConexionApi(): Conexion {
  const [estado, setEstado] = useState<Conexion>('comprobando')
  useEffect(() => {
    if (USE_MOCK) return
    let activo = true
    const comprobar = () =>
      http.get('/ayuda/visualizaciones', { timeout: 5_000 })
        .then(() => activo && setEstado('conectada'))
        .catch(() => activo && setEstado('sin-conexion'))
    comprobar()
    const id = window.setInterval(comprobar, INTERVALO_MS)
    window.addEventListener('focus', comprobar)
    return () => { activo = false; window.clearInterval(id); window.removeEventListener('focus', comprobar) }
  }, [])
  return estado
}

const INDICADOR: Record<Conexion, { color: string; texto: string }> = {
  comprobando: { color: 'var(--border-strong)', texto: 'Comprobando conexión…' },
  conectada: { color: 'var(--ok)', texto: 'API REST conectada' },
  'sin-conexion': { color: 'var(--danger)', texto: 'Sin conexión con la API REST' },
}

export function Footer() {
  const conexion = useConexionApi()
  const ind = USE_MOCK ? { color: 'var(--warn)', texto: 'Modo simulado (sin backend)' } : INDICADOR[conexion]
  return (
    <footer className="app-footer">
      <span>UX-BioDash v1.0.0-BETA | Sistema de Visualización y Análisis Biométrico</span>
      {window.uxbiodash && <span className="badge" title={`Electron ${window.uxbiodash.versiones.electron}`}>Aplicación de escritorio</span>}
      <span className="hide-sm">Facultad de Estadística e Informática - Universidad Veracruzana</span>
      <span className="row" style={{ gap: 6 }} role="status" aria-live="polite">
        <i className="status-dot" style={{ background: ind.color }} />
        {ind.texto}
      </span>
    </footer>
  )
}
