import { useCallback, useState } from 'react'
import { CalendarPlus, Pencil, Play, Trash2, XCircle } from 'lucide-react'
import { Link } from 'react-router-dom'
import { api, getApiErrorMessage } from '../api/client.js'
import { useApiResource } from '../hooks/useApiResource.js'
import { Badge, Button, Card, DataTable, Modal } from '../components/ui/index.jsx'
import { EmptyState, ErrorState, LoadingState, PageHeader } from '../components/common/PageComponents.jsx'
import { useToast } from '../components/ui/index.jsx'

const EMPTY_MATCH = {
  matchName: '',
  teamAId: '',
  teamBId: '',
  venue: '',
  matchType: 'T20',
  totalOvers: 20,
  tossWinnerId: '',
  tossDecision: 'BAT',
  scheduledAt: '',
}

function scheduledAtForApi(value) {
  if (!value) return null
  return value.length === 16 ? `${value}:00` : value
}

export function MatchManagementPage() {
  const notify = useToast()
  const request = useCallback(async (signal) => {
    const [matchesResponse, teamsResponse] = await Promise.all([
      api.get('/api/matches', { signal }),
      api.get('/api/teams', { signal }),
    ])
    return { matches: matchesResponse.data, teams: teamsResponse.data }
  }, [])
  const { data, loading, error, refresh } = useApiResource('admin-matches', request, { pollMs: 30000 })
  const [selected, setSelected] = useState(null)
  const [form, setForm] = useState(EMPTY_MATCH)
  const [formOpen, setFormOpen] = useState(false)
  const [pendingAction, setPendingAction] = useState(null)
  const [saving, setSaving] = useState(false)
  const [actionError, setActionError] = useState('')

  function openCreate() {
    setSelected(null)
    setForm(EMPTY_MATCH)
    setActionError('')
    setFormOpen(true)
  }

  function openEdit(match) {
    setSelected(match)
    setForm({
      matchName: match.matchName || '',
      teamAId: String(match.teamA?.id || ''),
      teamBId: String(match.teamB?.id || ''),
      venue: match.venue || '',
      matchType: match.matchType || 'T20',
      totalOvers: match.totalOvers || 20,
      tossWinnerId: String(match.tossWinner?.id || ''),
      tossDecision: match.tossDecision || 'BAT',
      scheduledAt: match.scheduledAt ? match.scheduledAt.slice(0, 16) : '',
    })
    setActionError('')
    setFormOpen(true)
  }

  async function submit(event) {
    event.preventDefault()
    setSaving(true)
    setActionError('')
    const payload = {
      ...form,
      teamAId: Number(form.teamAId),
      teamBId: Number(form.teamBId),
      totalOvers: Number(form.totalOvers),
      tossWinnerId: Number(form.tossWinnerId),
      scheduledAt: scheduledAtForApi(form.scheduledAt),
    }
    try {
      if (selected) await api.put(`/api/matches/${selected.id}`, payload)
      else await api.post('/api/matches', payload)
      setFormOpen(false)
      refresh()
      notify(selected ? 'Match updated.' : 'Match scheduled.', 'success')
    } catch (cause) {
      setActionError(getApiErrorMessage(cause, 'Unable to save this match.'))
    } finally {
      setSaving(false)
    }
  }

  async function runAction() {
    if (!pendingAction) return
    setSaving(true)
    setActionError('')
    try {
      if (pendingAction.type === 'delete') await api.delete(`/api/matches/${pendingAction.match.id}`)
      else await api.post(`/api/matches/${pendingAction.match.id}/${pendingAction.type}`)
      notify(
        pendingAction.type === 'start'
          ? 'Match started.'
          : pendingAction.type === 'abandon'
            ? 'Match marked as abandoned.'
            : 'Match deleted.',
        'success',
      )
      setPendingAction(null)
      refresh()
    } catch (cause) {
      setActionError(getApiErrorMessage(cause, 'Unable to complete this match action.'))
    } finally {
      setSaving(false)
    }
  }

  if (loading && !data) return <LoadingState label="Loading matches…" />
  if (error && !data) return <ErrorState error={getApiErrorMessage(error)} onRetry={refresh} />

  const teams = data?.teams || []
  const selectableTeams = teams.filter((team) => !team.archived
    || String(team.id) === form.teamAId
    || String(team.id) === form.teamBId)
  const teamOptions = selectableTeams.filter((team) => String(team.id) === form.teamAId || String(team.id) === form.teamBId)
  const columns = [
    { key: 'matchName', label: 'Match', render: (match) => <Link className="table-link" to={`/matches/${match.id}`}>{match.matchName}</Link> },
    { key: 'teams', label: 'Teams', render: (match) => `${match.teamA?.shortName || '—'} vs ${match.teamB?.shortName || '—'}` },
    { key: 'matchType', label: 'Format', render: (match) => `${match.matchType}${match.totalOvers ? ` · ${match.totalOvers} ov` : ''}` },
    { key: 'status', label: 'Status', render: (match) => <Badge variant={match.status === 'LIVE' ? 'live' : match.status === 'COMPLETED' ? 'success' : 'neutral'}>{match.status}</Badge> },
    { key: 'result', label: 'Result', render: (match) => match.resultSummary || match.winnerTeam?.teamName && `${match.winnerTeam.teamName} won` || '—' },
    { key: 'scheduledAt', label: 'Scheduled', render: (match) => match.scheduledAt ? new Date(match.scheduledAt).toLocaleString() : '—' },
    {
      key: 'actions',
      label: 'Actions',
      render: (match) => (
        <div className="table-actions">
          {match.status === 'SCHEDULED' && <>
            <Button variant="ghost" size="small" aria-label={`Start ${match.matchName}`} onClick={() => { setPendingAction({ type: 'start', match }); setActionError('') }}><Play size={14} /></Button>
            <Button variant="ghost" size="small" aria-label={`Edit ${match.matchName}`} onClick={() => openEdit(match)}><Pencil size={14} /></Button>
            <Button variant="ghost" size="small" aria-label={`Delete ${match.matchName}`} onClick={() => { setPendingAction({ type: 'delete', match }); setActionError('') }}><Trash2 size={14} /></Button>
          </>}
          {(match.status === 'LIVE' || match.status === 'SCHEDULED') && (
            <Button variant="ghost" size="small" aria-label={`Abandon ${match.matchName}`} onClick={() => { setPendingAction({ type: 'abandon', match }); setActionError('') }}><XCircle size={14} /></Button>
          )}
        </div>
      ),
    },
  ]

  return (
    <>
      <PageHeader
        eyebrow="ADMIN WORKSPACE"
        title="Match management"
        description="Schedule fixtures and manage match state using the existing match service."
        actions={<Button onClick={openCreate}><CalendarPlus size={15} /> Schedule match</Button>}
      />
      {error && <ErrorState error={getApiErrorMessage(error)} onRetry={refresh} />}
      {data?.matches.length
        ? <Card className="table-card"><DataTable columns={columns} rows={data.matches} rowKey={(match) => match.id} /></Card>
        : <EmptyState title="No matches yet" description="Create a fixture after teams are available." />}

      <Modal open={formOpen} title={selected ? 'Edit scheduled match' : 'Schedule a match'} onClose={() => !saving && setFormOpen(false)}>
        <form className="management-form" onSubmit={submit}>
          <label>Match name<input required maxLength={150} value={form.matchName} onChange={(event) => setForm({ ...form, matchName: event.target.value })} /></label>
          <div className="form-grid">
            <label>Team A<select required value={form.teamAId} onChange={(event) => setForm({ ...form, teamAId: event.target.value, tossWinnerId: '' })}><option value="">Select a team</option>{selectableTeams.map((team) => <option key={team.id} value={team.id}>{team.teamName}{team.archived ? ' (archived)' : ''}</option>)}</select></label>
            <label>Team B<select required value={form.teamBId} onChange={(event) => setForm({ ...form, teamBId: event.target.value, tossWinnerId: '' })}><option value="">Select a team</option>{selectableTeams.map((team) => <option key={team.id} value={team.id} disabled={String(team.id) === form.teamAId}>{team.teamName}{team.archived ? ' (archived)' : ''}</option>)}</select></label>
          </div>
          <label>Venue<input required maxLength={150} value={form.venue} onChange={(event) => setForm({ ...form, venue: event.target.value })} /></label>
          <div className="form-grid">
            <label>Format<select required value={form.matchType} onChange={(event) => setForm({ ...form, matchType: event.target.value })}><option value="T20">T20</option><option value="ODI">ODI</option><option value="TEST">Test</option></select></label>
            <label>Total overs<input required type="number" min="1" value={form.totalOvers} onChange={(event) => setForm({ ...form, totalOvers: event.target.value })} /></label>
          </div>
          <div className="form-grid">
            <label>Toss winner<select required value={form.tossWinnerId} onChange={(event) => setForm({ ...form, tossWinnerId: event.target.value })}><option value="">Select a team</option>{teamOptions.map((team) => <option key={team.id} value={team.id}>{team.teamName}</option>)}</select></label>
            <label>Toss decision<select required value={form.tossDecision} onChange={(event) => setForm({ ...form, tossDecision: event.target.value })}><option value="BAT">Bat</option><option value="BOWL">Bowl</option></select></label>
          </div>
          <label>Scheduled at <span className="optional-label">Optional</span><input type="datetime-local" value={form.scheduledAt} onChange={(event) => setForm({ ...form, scheduledAt: event.target.value })} /></label>
          {form.teamAId && form.teamAId === form.teamBId && <p className="form-error">Choose two different teams.</p>}
          {actionError && <p className="form-error" role="alert">{actionError}</p>}
          <div className="modal-actions">
            <Button variant="secondary" type="button" disabled={saving} onClick={() => setFormOpen(false)}>Cancel</Button>
            <Button type="submit" disabled={saving || !teams.length || form.teamAId === form.teamBId || !form.tossWinnerId}>{saving ? 'Saving…' : selected ? 'Save changes' : 'Schedule match'}</Button>
          </div>
        </form>
      </Modal>

      <Modal
        open={Boolean(pendingAction)}
        title={pendingAction?.type === 'start' ? 'Start match' : pendingAction?.type === 'abandon' ? 'Abandon match' : 'Delete match'}
        onClose={() => !saving && setPendingAction(null)}
      >
        <div className="confirm-content">
          <p>
            {pendingAction?.type === 'start' && <>Start <strong>{pendingAction.match.matchName}</strong> now?</>}
            {pendingAction?.type === 'abandon' && <>Mark <strong>{pendingAction.match.matchName}</strong> as abandoned?</>}
            {pendingAction?.type === 'delete' && <>Delete <strong>{pendingAction.match.matchName}</strong>? This action cannot be undone.</>}
          </p>
          {actionError && <p className="form-error" role="alert">{actionError}</p>}
          <div className="modal-actions">
            <Button variant="secondary" disabled={saving} onClick={() => setPendingAction(null)}>Cancel</Button>
            <Button variant={pendingAction?.type === 'delete' || pendingAction?.type === 'abandon' ? 'danger' : 'primary'} disabled={saving} onClick={runAction}>{saving ? 'Working…' : 'Confirm'}</Button>
          </div>
        </div>
      </Modal>
    </>
  )
}
