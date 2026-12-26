import { useCallback, useEffect, useRef, useState } from 'react'
import { isRequestCancelled } from '../api/client.js'

export function useApiResource(key, request, { pollMs = 0, enabled = true } = {}) {
  const requestRef = useRef(request)
  const version = useRef(0)
  const [reloadId, setReloadId] = useState(0)
  const [resource, setResource] = useState({
    key,
    data: null,
    loading: enabled,
    error: null,
  })
  const resourceRef = useRef(resource)
  const visibleResource = resource.key === key
    ? resource
    : { key, data: null, loading: enabled, error: null }

  useEffect(() => {
    requestRef.current = request
  }, [request])
  resourceRef.current = visibleResource

  useEffect(() => {
    version.current += 1
    setResource((current) => current.key === key
      ? current
      : { key, data: null, loading: enabled, error: null })
  }, [enabled, key])

  const refresh = useCallback(() => setReloadId((current) => current + 1), [])
  const updateData = useCallback((updater) => {
    version.current += 1
    setResource((current) => ({
      ...current,
      data: typeof updater === 'function' ? updater(current.data) : updater,
      error: null,
    }))
  }, [])

  useEffect(() => {
    if (!enabled) {
      setResource((current) => ({ ...current, loading: false }))
      return undefined
    }

    let active = true
    let timer = null
    let controller = null
    let inFlight = false
    let refreshOnVisible = false

    const schedule = () => {
      const delay = typeof pollMs === 'function' ? pollMs(resourceRef.current.data) : pollMs
      if (active && delay > 0 && !document.hidden) {
        timer = setTimeout(load, delay)
      }
    }

    const load = async () => {
      if (!active || document.hidden) return
      if (inFlight) {
        refreshOnVisible = true
        return
      }
      inFlight = true
      controller = new AbortController()
      const requestVersion = version.current
      setResource((current) => ({
        key,
        data: current.key === key ? current.data : null,
        loading: (current.key === key ? current.data : null) === null,
        error: null,
      }))
      try {
        const data = await requestRef.current(controller.signal)
        if (active && requestVersion === version.current) {
          setResource({ key, data, loading: false, error: null })
        }
      } catch (error) {
        if (active && !isRequestCancelled(error)) {
          setResource((current) => ({
            key,
            data: current.key === key ? current.data : null,
            loading: false,
            error,
          }))
        }
      } finally {
        inFlight = false
        controller = null
        if (!active) return
        if (refreshOnVisible && !document.hidden) {
          refreshOnVisible = false
          void load()
        } else {
          schedule()
        }
      }
    }

    const handleVisibility = () => {
      if (document.hidden) {
        if (timer) clearTimeout(timer)
      } else {
        if (timer) clearTimeout(timer)
        if (inFlight) refreshOnVisible = true
        else void load()
      }
    }

    document.addEventListener('visibilitychange', handleVisibility)
    void load()
    return () => {
      active = false
      if (timer) clearTimeout(timer)
      controller?.abort()
      document.removeEventListener('visibilitychange', handleVisibility)
    }
  }, [enabled, key, pollMs, reloadId])

  return { ...visibleResource, refresh, updateData }
}
