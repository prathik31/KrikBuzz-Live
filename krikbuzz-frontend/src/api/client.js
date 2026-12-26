import axios from 'axios'

const TOKEN_KEY = 'krikbuzzToken'

export const api = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '',
  timeout: 15000,
})

api.interceptors.request.use((config) => {
  const token = sessionStorage.getItem(TOKEN_KEY)
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})

api.interceptors.response.use(
  (response) => response,
  (error) => {
    const requestUrl = error.config?.url || ''
    const isAuthRequest = requestUrl.includes('/api/auth/login')
      || requestUrl.includes('/api/auth/signup')
    if (error.response?.status === 401 && !isAuthRequest) {
      window.dispatchEvent(new Event('krikbuzz:unauthorized'))
    }
    return Promise.reject(error)
  },
)

export function getApiErrorMessage(error, fallback = 'Something went wrong. Please try again.') {
  if (error.response?.status === 401) return 'Your session has expired. Please sign in again.'
  if (error.response?.status === 403) return 'You do not have permission to perform this action.'
  if (error.response?.data?.message) return error.response.data.message
  if (error.response?.data?.error) return error.response.data.error
  if (!error.response && error.message && !error.request) return error.message
  if (!error.response) return 'Unable to reach Krikbuzz Live. Check your connection and try again.'
  return fallback
}

export function isRequestCancelled(error) {
  return axios.isCancel(error) || error.code === 'ERR_CANCELED'
}
