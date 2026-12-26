import { createContext, useCallback, useContext, useEffect, useRef, useState } from 'react'
import { createPortal } from 'react-dom'
import { Check, Info, LoaderCircle, TriangleAlert, X } from 'lucide-react'

const ToastContext = createContext(null)

export function ToastProvider({ children }) {
  const [toasts, setToasts] = useState([])
  const timers = useRef(new Map())
  const nextId = useRef(0)

  const dismiss = useCallback((id) => {
    const timer = timers.current.get(id)
    if (timer) clearTimeout(timer)
    timers.current.delete(id)
    setToasts((current) => current.filter((toast) => toast.id !== id))
  }, [])

  const notify = useCallback((message, variant = 'info') => {
    const id = ++nextId.current
    setToasts((current) => [...current, { id, message, variant }])
    timers.current.set(id, setTimeout(() => dismiss(id), 4500))
  }, [dismiss])

  useEffect(() => () => {
    timers.current.forEach((timer) => clearTimeout(timer))
    timers.current.clear()
  }, [])

  return (
    <ToastContext.Provider value={notify}>
      {children}
      <div className="toast-stack" aria-live="polite" aria-relevant="additions">
        {toasts.map((toast) => (
          <Toast key={toast.id} {...toast} onDismiss={() => dismiss(toast.id)} />
        ))}
      </div>
    </ToastContext.Provider>
  )
}

export function useToast() {
  const notify = useContext(ToastContext)
  if (!notify) throw new Error('useToast must be used inside ToastProvider')
  return notify
}

function Toast({ message, variant, onDismiss }) {
  const Icon = variant === 'success' ? Check : variant === 'error' ? TriangleAlert : Info
  return (
    <div className={`toast toast-${variant}`} role={variant === 'error' ? 'alert' : 'status'}>
      <Icon size={17} aria-hidden="true" />
      <span>{message}</span>
      <button className="icon-button toast-dismiss" type="button" aria-label="Dismiss notification" onClick={onDismiss}>
        <X size={16} aria-hidden="true" />
      </button>
    </div>
  )
}

export function Card({ as: Element = 'div', className = '', children, ...props }) {
  return <Element className={`ui-card ${className}`.trim()} {...props}>{children}</Element>
}

export function Button({
  variant = 'primary',
  size = 'medium',
  className = '',
  children,
  ...props
}) {
  return (
    <button className={`ui-button button-${variant} button-${size} ${className}`.trim()} {...props}>
      {children}
    </button>
  )
}

export function Badge({ variant = 'neutral', children, className = '' }) {
  return <span className={`ui-badge badge-${variant} ${className}`.trim()}>{children}</span>
}

export function Loader({ label = 'Loading', className = '' }) {
  return (
    <div className={`ui-loader ${className}`} role="status">
      <LoaderCircle className="loader-spinner" size={18} aria-hidden="true" />
      <span>{label}</span>
    </div>
  )
}

export function Skeleton({ className = '', ...props }) {
  return <span className={`ui-skeleton ${className}`.trim()} aria-hidden="true" {...props} />
}

export function DataTable({ columns, rows, rowKey = (row) => row.id, emptyMessage = 'No data to display.' }) {
  return (
    <div className="table-scroll">
      <table className="ui-table">
        <thead>
          <tr>{columns.map((column) => <th key={column.key} scope="col">{column.label}</th>)}</tr>
        </thead>
        <tbody>
          {rows.length === 0
            ? <tr><td className="table-empty" colSpan={columns.length}>{emptyMessage}</td></tr>
            : rows.map((row, index) => (
              <tr key={rowKey(row, index)}>
                {columns.map((column) => (
                  <td key={column.key}>
                    {column.render ? column.render(row) : row[column.key]}
                  </td>
                ))}
              </tr>
            ))}
        </tbody>
      </table>
    </div>
  )
}

export function Modal({ open, title, onClose, children, className = '' }) {
  useEffect(() => {
    if (!open) return undefined
    function handleKeyDown(event) {
      if (event.key === 'Escape') onClose()
    }
    document.addEventListener('keydown', handleKeyDown)
    return () => document.removeEventListener('keydown', handleKeyDown)
  }, [open, onClose])

  if (!open) return null
  return createPortal(
    <div className="modal-backdrop" onMouseDown={(event) => {
      if (event.target === event.currentTarget) onClose()
    }}>
      <section className={`ui-modal ${className}`.trim()} role="dialog" aria-modal="true" aria-label={title}>
        <header className="modal-header">
          <h2>{title}</h2>
          <button className="icon-button" type="button" aria-label="Close dialog" onClick={onClose}>
            <X size={18} aria-hidden="true" />
          </button>
        </header>
        {children}
      </section>
    </div>,
    document.body,
  )
}
