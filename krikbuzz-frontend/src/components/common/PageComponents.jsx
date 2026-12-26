import { AlertCircle, ArrowRight, Inbox, RotateCw } from 'lucide-react'
import { Link } from 'react-router-dom'
import { Button, Card, Loader } from '../ui/index.jsx'

export function PageHeader({ eyebrow, title, description, actions }) {
  return (
    <header className="workspace-page-header">
      <div>
        {eyebrow && <p className="eyebrow">{eyebrow}</p>}
        <h1>{title}</h1>
        {description && <p className="workspace-page-description">{description}</p>}
      </div>
      {actions && <div className="workspace-page-actions">{actions}</div>}
    </header>
  )
}

export function StatCard({ label, value, detail, icon: Icon }) {
  return (
    <Card className="stat-card">
      <div className="stat-card-top">
        <span>{label}</span>
        {Icon && <span className="stat-icon"><Icon size={17} /></span>}
      </div>
      <strong>{value}</strong>
      {detail && <small>{detail}</small>}
    </Card>
  )
}

export function LoadingState({ label = 'Loading data…' }) {
  return <div className="page-state"><Loader label={label} /></div>
}

export function ErrorState({ error, onRetry }) {
  return (
    <Card className="state-card state-error" role="alert">
      <AlertCircle size={20} />
      <div>
        <strong>We couldn’t load this data</strong>
        <p>{error}</p>
        {onRetry && <Button variant="secondary" size="small" onClick={onRetry}><RotateCw size={14} /> Try again</Button>}
      </div>
    </Card>
  )
}

export function EmptyState({ title, description, action }) {
  return (
    <Card className="state-card">
      <Inbox size={22} />
      <div>
        <strong>{title}</strong>
        {description && <p>{description}</p>}
        {action && <Link className="text-action" to={action.to}>{action.label}<ArrowRight size={14} /></Link>}
      </div>
    </Card>
  )
}

export function PageLoading({ label = 'Loading Krikbuzz Live' }) {
  return <main className="full-page-loading"><Loader label={label} /></main>
}
